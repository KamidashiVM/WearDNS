package ru.wear.activation

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.math.BigInteger
import java.io.IOException
import io.github.muntashirakon.adb.AdbStream
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.cert.Certificate
import java.util.Date
import java.util.concurrent.TimeUnit


internal fun localIp(ip: String): Boolean {
    val parts = ip.split('.')
    if (parts.size != 4 || parts.any { !it.matches(Regex("0|[1-9][0-9]{0,2}")) || it.toInt() !in 0..255 }) return false
    val (a,b) = parts.map(String::toInt)
    return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168)
}

internal fun validEntry(pair: Int, connect: Int, code: String) =
    pair in 1024..65535 && connect in 1024..65535 && pair != connect && code.matches(Regex("[0-9]{6}"))


internal enum class Stage { PAIR, CONNECT, VERIFY_WATCH, VERIFY_PACKAGE, TRANSFER, INSTALL, GRANT, CHECK, DONE }
internal data class Progress(val stage: Stage, val sent: Long = 0, val total: Long = 0)
internal data class Outcome(val installed: Operation? = null, val granted: Boolean = false, val newer: Boolean = false)
internal interface SetupUi {
    fun progress(value: Progress)
    fun choose(state: WatchState): Operation
    fun installed(action: Operation)
}

// The library caches its TLS context, so each session lives in a separate, short-lived process.
private class Client(private val ui: SetupUi) : AbsAdbConnectionManager() {
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val cert: Certificate
    init {
        setApi(Build.VERSION.SDK_INT)
        setTimeout(12,TimeUnit.SECONDS)
        setThrowOnUnauthorised(true)
        val name = X500Name("CN=WearDNS")
        val now = System.currentTimeMillis()
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(keys.private)
        cert = JcaX509CertificateConverter().getCertificate(
            JcaX509v3CertificateBuilder(name,BigInteger(128,SecureRandom()).setBit(0),
                Date(now - 60000),Date(now + 86400000),name,keys.public).build(signer))
    }
    override fun getPrivateKey() = keys.private
    override fun getCertificate() = cert
    override fun getDeviceName() = "WearDNS"


    private fun step(stage: Stage) = ui.progress(Progress(stage))

    private fun AdbStream.response(marker: String): String {
        val chunk = ByteArray(4096)
        val out = StringBuilder()
        while (out.length < 32768) {
            val n = read(chunk,0,chunk.size)
            if (n <= 0) throw IOException()
            out.append(String(chunk,0,n,Charsets.UTF_8))
            val text = out.toString().replace("\r","")
            if (text.lineSequence().any { it == marker }) return text.substringBefore(marker).trim()
            if (marker == "Success") when {
                "INSUFFICIENT_STORAGE" in text || "No space left" in text -> throw SetupFailure(Problem.SPACE)
                "UPDATE_INCOMPATIBLE" in text || "signatures do not match" in text -> throw SetupFailure(Problem.SIGNATURE)
                "Failure [" in text || "Error:" in text -> throw SetupFailure(Problem.INSTALL)
            }
        }
        throw SetupFailure(Problem.PACKAGE)
    }

    private fun query(command: String): String =
        openStream("exec:$command && echo WEARDNS_END").use { it.response("WEARDNS_END") }

    private fun path() = basePath(query("pm list packages -f $WATCH"))
    private fun granted() = parsePermission(query(
        "dumpsys package $WATCH | grep -F -e 'Package [$WATCH]' -e '$PERMISSION'"))

    private fun remoteDigest(path: String) = query("sha256sum '$path'").substringBefore(" ")

    private fun inspect(context: Context, path: String, bundled: Archive): Archive {
        val hash = remoteDigest(path)
        if (hash == bundled.digest) return bundled
        val length = query("stat -c %s '$path'").toLongOrNull()?.takeIf { it in 1..MAX_ARCHIVE }
            ?: throw SetupFailure(Problem.PACKAGE)
        val remote = context.checkedArchive { file ->
            if (context.cacheDir.usableSpace < length) throw SetupFailure(Problem.SPACE)
            openStream("exec:cat '$path'").use { stream ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var left = length
                    while (left > 0) {
                        val n = stream.read(buffer,0,minOf(buffer.size.toLong(),left).toInt())
                        if (n <= 0) throw IOException()
                        output.write(buffer,0,n)
                        left -= n
                    }
                }
            }
        }
        if (remote.digest != hash) throw SetupFailure(Problem.PACKAGE)
        validateIdentity(bundled,remote)
        return remote
    }

    private fun install(context: Context) {
        context.assets.openFd(APK).use { apk ->
            val total = apk.length
            if (total !in 1..MAX_ARCHIVE) throw SetupFailure(Problem.PACKAGE)
            ui.progress(Progress(Stage.TRANSFER,0,total))
            openStream("exec:cmd package install -r -S $total").use { stream ->
                apk.createInputStream().use { source ->
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    var reported = 0L
                    while (sent < total) {
                        val n = source.read(buffer)
                        if (n <= 0) throw IOException()
                        stream.write(buffer,0,n)
                        sent += n
                        if (sent == total || sent - reported >= 256 * 1024) {
                            ui.progress(Progress(Stage.TRANSFER,sent,total))
                            reported = sent
                        }
                    }
                    stream.flush()
                }
                step(Stage.INSTALL)
                stream.response("Success")
            }
        }
    }

    fun runSetup(context: Context): Outcome {
        step(Stage.VERIFY_WATCH)
        if (query("pm list features | grep -Fx feature:android.hardware.type.watch") !=
            "feature:android.hardware.type.watch") throw SetupFailure(Problem.WATCH)
        step(Stage.VERIFY_PACKAGE)
        val local = context.packageName == WATCH
        var performed: Operation? = null
        if (!local) {
            val bundled = context.checkedArchive { file ->
                context.assets.open(APK).use { source ->
                    file.outputStream().use { output -> source.copyTo(output,64 * 1024) }
                }
            }
            val initialPath = path()
            val old = initialPath?.let { inspect(context,it,bundled) }
            val state = WatchState(old?.version,bundled.version,old != null && granted())
            if (state.actions().isEmpty()) return Outcome(granted=true,newer=old != null && old.version > bundled.version)
            val action = ui.choose(state)
            check(action in state.actions())
            step(Stage.VERIFY_PACKAGE)
            if (path() != initialPath || (initialPath != null && remoteDigest(initialPath) != old?.digest))
                throw SetupFailure(Problem.PACKAGE)
            if (action != Operation.GRANT) {
                install(context)
                step(Stage.VERIFY_PACKAGE)
                val updatedPath = path() ?: throw SetupFailure(Problem.PACKAGE)
                if (remoteDigest(updatedPath) != bundled.digest) throw SetupFailure(Problem.PACKAGE)
                ui.installed(action)
                performed = action
                if (action == Operation.UPDATE) {
                    if (granted()) return Outcome(action,true)
                    ui.choose(WatchState(bundled.version,bundled.version,false))
                    step(Stage.VERIFY_PACKAGE)
                    if (path() != updatedPath || remoteDigest(updatedPath) != bundled.digest)
                        throw SetupFailure(Problem.PACKAGE)
                }
            }
        } else {
            // The local client is running inside WearDNS itself, with no external package input.
            if (query("pm path $WATCH").lineSequence().none { it == "package:${context.applicationInfo.sourceDir}" })
                throw SetupFailure(Problem.PACKAGE)
        }
        step(Stage.GRANT)
        query("pm grant $WATCH $PERMISSION")
        step(Stage.CHECK)
        val confirmed = if (local) context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
            else granted()
        if (!confirmed) throw SetupFailure(Problem.DENIED)
        return Outcome(performed,true)
    }
}

internal fun activate(context: Context, ip: String, pairPort: Int, connectPort: Int,
                      code: String, ui: SetupUi): Outcome {
    val host = if (context.packageName == WATCH) "127.0.0.1" else ip.also { require(localIp(it)) }
    require(validEntry(pairPort,connectPort,code))
    ui.progress(Progress(Stage.PAIR))
    val client = Client(ui)
    try {
        check(client.pair(host,pairPort,code))
        ui.progress(Progress(Stage.CONNECT))
        check(client.connect(host,connectPort))
        return client.runSetup(context)
    } finally {
        runCatching { client.disconnect() }
        runCatching { client.close() }
    }
}
