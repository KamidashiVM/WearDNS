package ru.wear.dns

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.*
import android.os.CancellationSignal
import android.provider.Settings
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import kotlin.coroutines.resume

class SystemDns(ctx: Context) : SettingsPort {
    private val cr = ctx.contentResolver
    private fun key(mode: Boolean) = if (mode) "private_dns_mode" else "private_dns_specifier"
    override fun read() = Dns(Settings.Global.getString(cr,key(true)),Settings.Global.getString(cr,key(false)))
    override fun put(modeKey: Boolean,value: String?) = Settings.Global.putString(cr,key(modeKey),value)
    fun observe(observer: ContentObserver) {
        cr.registerContentObserver(Settings.Global.getUriFor(key(true)), false, observer)
        cr.registerContentObserver(Settings.Global.getUriFor(key(false)), false, observer)
    }
}

fun NetworkCapabilities?.route(): Route {
    if (this == null) return Route.NONE
    return classifyRoute(hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
        hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH),
        hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR), hasTransport(NetworkCapabilities.TRANSPORT_VPN))
}

internal data class Protection(val active: Boolean, val server: String?) {
    fun confirms(dns: Dns) = when (dns.mode) {
        STRICT -> active && !dns.host.isNullOrBlank() && dns.host.equals(server, true)
        OFF -> !active && server == null
        AUTO -> server == null
        null -> true
        else -> false
    }
}

internal fun LinkProperties.protection() = Protection(isPrivateDnsActive, privateDnsServerName?.lowercase())

internal data class Snapshot(
    val dns: Dns?, val allowed: Boolean, val network: Network?, val route: Route,
    val protection: Protection?
)

/** Includes synchronous Binder calls. Call on the I/O dispatcher only. */
internal fun Context.snapshot(cm: ConnectivityManager, port: SettingsPort): Snapshot {
    val dns = runCatching { port.read() }.getOrNull()
    val allowed = checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    val network = cm.activeNetwork
    return Snapshot(dns, allowed, network, cm.getNetworkCapabilities(network).route(),
        cm.getLinkProperties(network)?.protection())
}

suspend fun probe(network: Network): Boolean? = withTimeoutOrNull(4500) {
    suspendCancellableCoroutine<Boolean> { result ->
        val cancel = CancellationSignal()
        result.invokeOnCancellation { cancel.cancel() }
        DnsResolver.getInstance().query(network, "example.com",
            DnsResolver.FLAG_NO_CACHE_LOOKUP,
            { it.run() },cancel,object : DnsResolver.Callback<List<InetAddress>> {
                override fun onAnswer(answer: List<InetAddress>, rcode: Int) {
                    result.resume(rcode == 0 && answer.isNotEmpty())
                }
                override fun onError(error: DnsResolver.DnsException) { result.resume(false) }
            })
    }
}
