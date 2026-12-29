package ru.wear.activation

import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import java.security.MessageDigest

internal const val WATCH = "ru.wear.dns"
internal const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
internal const val APK = "WearDNS.apk"
internal const val MAX_ARCHIVE = 128L * 1024 * 1024

internal enum class Operation { INSTALL, UPDATE, GRANT }
internal enum class Problem { WATCH, PACKAGE, SIGNATURE, SPACE, INSTALL, DENIED, TIMEOUT }
internal class SetupFailure(val problem: Problem) : Exception()

internal data class Archive(val version: Long, val signers: Set<String>, val digest: String)
internal data class WatchState(val installed: Long?, val available: Long, val granted: Boolean) {
    fun actions(): List<Operation> = when {
        installed == null -> listOf(Operation.INSTALL)
        else -> buildList {
            if (installed < available) add(Operation.UPDATE)
            if (!granted) add(Operation.GRANT)
        }
    }
}

internal fun validateIdentity(bundled: Archive, remote: Archive) {
    if (bundled.signers.isEmpty() || bundled.signers != remote.signers)
        throw SetupFailure(Problem.SIGNATURE)
}

// Accept only an exact package match and an ordinary base APK. Never interpolate unchecked shell output.
internal fun basePath(lines: String): String? {
    val entries = lines.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    if (entries.any { !it.startsWith("package:") || '=' !in it }) throw SetupFailure(Problem.PACKAGE)
    val match = entries.filter { it.substringAfterLast('=') == WATCH }
    if (match.isEmpty()) return null
    val path = match.singleOrNull()?.removePrefix("package:")?.substringBeforeLast('=')
    if (path == null || !Regex("/data/app/(?:[A-Za-z0-9._~=+-]+/)+base[.]apk").matches(path)
        || "/../" in path || "/./" in path) throw SetupFailure(Problem.PACKAGE)
    return path
}

internal fun parsePermission(report: String): Boolean {
    if (!report.lineSequence().any { it.trimStart().startsWith("Package [$WATCH]") } ||
        !report.contains(PERMISSION)) throw SetupFailure(Problem.PACKAGE)
    return report.lineSequence().any {
        it.trim().substringBefore(',') == "$PERMISSION: granted=true"
    }
}

private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

@Suppress("DEPRECATION")
internal fun Context.archive(file: File): Archive {
    val info = packageManager.getPackageArchiveInfo(file.absolutePath,PackageManager.GET_SIGNING_CERTIFICATES)
        ?: throw SetupFailure(Problem.PACKAGE)
    val certificates = info.signingInfo?.apkContentsSigners
    if (info.packageName != WATCH || info.longVersionCode <= 0 || certificates.isNullOrEmpty())
        throw SetupFailure(Problem.PACKAGE)
    val digest = MessageDigest.getInstance("SHA-256")
    val signers = certificates.map { digest.digest(it.toByteArray()).hex() }.toSet()
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer,0,n)
        }
    }
    return Archive(info.longVersionCode,signers,digest.digest().hex())
}

// One isolated activation process. Delete both on normal completion and on a retry after cancellation.
internal inline fun Context.checkedArchive(fill: (File) -> Unit): Archive {
    val file = File(cacheDir,"weardns-check.apk")
    try {
        fill(file)
        if (file.length() !in 1..MAX_ARCHIVE) throw SetupFailure(Problem.PACKAGE)
        return archive(file)
    } finally { file.delete() }
}
