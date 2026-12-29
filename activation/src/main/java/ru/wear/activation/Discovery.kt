package ru.wear.activation

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.net.Inet4Address
import java.net.NetworkInterface

internal data class Advert(val address: String, val pairing: Boolean, val port: Int)
internal fun List<Advert>.ports(address: String, pairing: Boolean) =
    filter { it.address == address && it.pairing == pairing }.map { it.port }.distinct().sorted()

// Both services must belong to the same host. A phone never dials a discovered peer automatically.
@Suppress("DEPRECATION")
internal class Discovery(context: Context, private val watch: Boolean,
                         private val found: (List<Advert>) -> Unit) {
    private val manager = context.getSystemService(NsdManager::class.java)
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var stopped = false
    private var active = cm.activeNetwork
    private var session: Session? = null
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        private fun refresh() {
            main.post {
                if (!stopped && active != cm.activeNetwork) {
                    active = cm.activeNetwork
                    session?.close()
                    found(emptyList())
                    session = Session()
                }
            }
        }
    }
    init {
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        session = Session()
    }

    private inner class Session {
        private var closed = false
        private val entries = mutableMapOf<Pair<Boolean,String>,Advert>()
        private val awaiting = mutableMapOf<Pair<Boolean,String>,NsdServiceInfo>()
        private val queue = ArrayDeque<Pair<Boolean,NsdServiceInfo>>()
        private var busy = false
        private val listeners = listOf(true,false).map { pairing ->
            val type = if (pairing) "_adb-tls-pairing._tcp" else "_adb-tls-connect._tcp"
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(t: String) = Unit
                override fun onDiscoveryStopped(t: String) = Unit
                override fun onStartDiscoveryFailed(t: String, e: Int) = Unit
                override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
                override fun onServiceLost(info: NsdServiceInfo) {
                    main.post {
                        if (closed) return@post
                        val key = pairing to info.serviceName
                        awaiting.remove(key)
                        if (entries.remove(key) != null) found(entries.values.toList())
                    }
                }
                override fun onServiceFound(info: NsdServiceInfo) {
                    main.post {
                        if (closed || queue.size >= 64) return@post
                        awaiting[pairing to info.serviceName] = info
                        queue.add(pairing to info)
                        resolveNext()
                    }
                }
            }.also { runCatching { manager.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,it) } }
        }

        private fun resolveNext() {
            if (closed || busy || queue.isEmpty()) return
            val (pairing, info) = queue.removeFirst()
            val key = pairing to info.serviceName
            if (awaiting[key] !== info) { resolveNext(); return }
            busy = true
            fun next(advert: Advert?) {
                main.post {
                    if (closed) return@post
                    busy = false
                    if (awaiting[key] === info) {
                        awaiting.remove(key)
                        if (advert == null) entries.remove(key) else entries[key] = advert
                        found(entries.values.distinct())
                    }
                    resolveNext()
                }
            }
            runCatching {
                manager.resolveService(info,object : NsdManager.ResolveListener {
                    override fun onResolveFailed(service: NsdServiceInfo,errorCode: Int) = next(null)
                    override fun onServiceResolved(service: NsdServiceInfo) {
                        next(runCatching { resolve(service,pairing) }.getOrNull())
                    }
                })
            }.onFailure { next(null) }
        }

        private fun resolve(service: NsdServiceInfo, pairing: Boolean): Advert? {
            val host = service.host ?: return null
            if (service.port !in 1024..65535) return null
            val local = NetworkInterface.getByInetAddress(host) != null
            if (watch) return if (local) Advert("127.0.0.1",pairing,service.port) else null
            if (local || host !is Inet4Address) return null
            val address = host.hostAddress ?: return null
            if (!localIp(address)) return null
            val wifi = active ?: return null
            if (cm.getNetworkCapabilities(wifi)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) return null
            if (Build.VERSION.SDK_INT >= 33 && service.network != null && service.network != wifi) return null
            if (cm.getLinkProperties(wifi)?.routes?.none { !it.isDefaultRoute && it.matches(host) } != false)
                return null
            return Advert(address,pairing,service.port)
        }

        fun close() {
            closed = true
            listeners.forEach { runCatching { manager.stopServiceDiscovery(it) } }
            queue.clear()
            awaiting.clear()
        }
    }

    fun close() {
        stopped = true
        session?.close()
        runCatching { cm.unregisterNetworkCallback(callback) }
        main.removeCallbacksAndMessages(null)
    }
}
