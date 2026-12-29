package ru.wear.dns

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.net.*
import android.os.SystemClock
import androidx.wear.tiles.TileService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Ui(
    val config: Config = Config(), val ready: Boolean = false,
    val dns: Dns? = null, val route: Route = Route.NONE, val allowed: Boolean = false,
    val running: Boolean = false, val status: Int = R.string.loading, val elapsed: Long? = null,
    val secure: Boolean = false, val feedback: Int = 0, val errorFeedback: Int = 0,
    val pendingDns: Dns? = null, val pauseReason: Int? = null
)

private fun Ui.tileStatus() = when (status) {
    R.string.failed, R.string.timeout, R.string.unconfirmed, R.string.write_error,
    R.string.checking, R.string.offline -> status
    else -> 0
}

private fun Ui.tileChanged(old: Ui): Boolean {
    if (dns != old.dns || allowed != old.allowed || route != old.route || ready != old.ready ||
        tileStatus() != old.tileStatus() || config.language != old.config.language ||
        (running && config.manual != null) != (old.running && old.config.manual != null)) return true
    if (config.profiles === old.config.profiles && config.favoriteOrder === old.config.favoriteOrder) return false
    return config.current(dns) != old.config.current(dns) || config.favorites() != old.config.favorites()
}

private data class Check(val id: Long, val network: Network, val route: Route, val target: Dns)

private fun Config.record(event: ChangeEvent): Config {
    val first = history.firstOrNull()
    val tail = if (first?.copy(at = event.at) == event) history.drop(1) else history
    return copy(history = listOf(event) + tail.take(19))
}

class WearDns : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val state = MutableStateFlow(Ui())
    private var ui: Ui
        get() = state.value
        set(value) {
            val old = state.value
            state.value = value
            if (old.ready && value.tileChanged(old)) requestTile(old)
        }
    private val cm by lazy { getSystemService(ConnectivityManager::class.java) }
    private val port by lazy { SystemDns(this) }
    private val lock = Mutex()
    private var refreshing: Job? = null
    private var selecting: Job? = null
    private var pending: Job? = null
    private var testing: Job? = null
    private var tileUpdate: Job? = null
    private var startMonitor: Job? = null
    private var network: Network? = null
    private val protection = MutableStateFlow<Protection?>(null)
    private var waitingForLink = false
    private var checkId = 0L
    private var selectId = 0L
    private var changed = 0L
    private var routeInvalidated = false
    @Volatile private var ruleId = 0L
    private var visible = false
    private var registered = false
    private val service get() = Intent(this, Monitor::class.java)

    private fun requestTile(before: Ui) {
        if (tileUpdate?.isActive == true) return
        tileUpdate = scope.launch {
            delay(100)
            if (!ui.tileChanged(before)) return@launch
            // No host on some watches. A tile failure must not block a DNS change.
            runCatching { TileService.getUpdater(this@WearDns).requestUpdate(DnsTile::class.java) }
        }
    }

    private fun action(block: suspend () -> Unit): Job = scope.launch {
        lock.withLock {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { pause(R.string.access_error) }
        }
    }

    private suspend fun read() = withContext(Dispatchers.IO) { snapshot(cm, port) }

    private suspend fun save(c: Config) {
        val old = ui.config.takeIf { ui.ready }
        if (c == old) return
        persist(c, old)
        ui = ui.copy(config = c, ready = true)
    }

    private fun cancelRule() {
        ++ruleId
        pending?.cancel()
        pending = null
    }

    private fun invalidate() {
        ++checkId
        waitingForLink = false
        testing?.cancel()
        testing = null
        ui = ui.copy(elapsed = null, status = R.string.unchecked)
        watch()
    }

    fun blocked() = pause(R.string.start_failed)

    private fun pause(reason: Int) {
        cancelRule()
        invalidate()
        ui = ui.copy(status = reason, running = false, pauseReason = reason)
        stopService(service)
        watch()
    }

    private fun link(value: Protection?) {
        if (value == protection.value) return
        if (!waitingForLink && (testing != null || ui.status == R.string.working ||
                ui.status == R.string.unconfirmed || ui.status == R.string.failed ||
                ui.status == R.string.timeout)) invalidate()
        protection.value = value
        ui = ui.copy(secure = value?.active == true)
    }

    private fun publish(s: Snapshot): Boolean {
        val moved = routeInvalidated || s.network != network || s.route != ui.route
        routeInvalidated = false
        if (moved) cancelRule()
        if (moved || s.dns != ui.dns) invalidate()
        network = s.network
        link(s.protection)
        ui = ui.copy(dns = s.dns, route = s.route, allowed = s.allowed)
        return moved
    }

    private suspend fun accept(s: Snapshot): Boolean {
        val moved = publish(s)
        val c = ui.config
        when {
            s.dns == null -> pause(R.string.read_failed)
            !s.dns.supported -> pause(R.string.unsupported)
            c.enabled && s.dns != c.expected -> {
                pause(R.string.external)
                save(c.copy(enabled = false, manual = null, expected = s.dns))
            }
            c.enabled && !s.allowed -> pause(R.string.need_adb)
            else -> {
                if (moved && ui.running) schedule()
                return true
            }
        }
        return false
    }

    private suspend fun loadStored() {
        if (ui.ready) return
        val stored = loadConfig() ?: return
        ui = ui.copy(config = stored, ready = true)
    }

    internal fun resumeAtBoot() = action {
        loadStored()
        if (ui.config.enabled) {
            try { startForegroundService(service) }
            catch (_: RuntimeException) { blocked() }
        }
    }

    fun refresh(): Job {
        refreshing?.takeIf { it.isActive }?.let { return it }
        return action {
            loadStored()
            // A callback that arrived during the Binder round trip supersedes its snapshot.
            do {
                val revision = changed
                val s = read()
                if (revision == changed) {
                    if (!ui.ready && s.dns != null) save(initial(s.dns))
                    if (revision == changed) accept(s)
                }
            } while (revision != changed)
        }.also { refreshing = it }
    }

    fun shown(value: Boolean) {
        visible = value
        watch()
        if (value) refresh()
    }

    private fun routeChanged() {
        ++changed
        routeInvalidated = true
        cancelRule()
        invalidate()
        refresh()
    }

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) {
            scope.launch { if (registered && network != n) routeChanged() }
        }
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            scope.launch { if (registered && (n != network || caps.route() != ui.route)) routeChanged() }
        }
        override fun onLinkPropertiesChanged(n: Network, lp: LinkProperties) {
            scope.launch {
                val value = lp.protection()
                if (registered && network == n && protection.value != value) {
                    ++changed
                    link(value)
                }
            }
        }
        override fun onLost(n: Network) {
            scope.launch { if (registered && network == n) routeChanged() }
        }
    }

    private val settings = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            scope.launch {
                if (registered) {
                    ++changed
                    refresh()
                }
            }
        }
    }

    private fun watch() {
        val needed = visible || ui.running || testing != null
        if (registered == needed) return
        try {
            if (needed) {
                cm.registerDefaultNetworkCallback(callback)
                port.observe(settings)
            } else {
                cm.unregisterNetworkCallback(callback)
                contentResolver.unregisterContentObserver(settings)
            }
            registered = needed
        } catch (_: RuntimeException) {
            runCatching { cm.unregisterNetworkCallback(callback) }
            runCatching { contentResolver.unregisterContentObserver(settings) }
            registered = false
            cancelRule()
            ui = ui.copy(running = false, status = R.string.monitor_error, pauseReason = R.string.monitor_error)
            stopService(service)
        }
    }

    fun monitor(start: Boolean) {
        startMonitor?.cancel()
        if (!start) {
            ui = ui.copy(running = false)
            cancelRule()
            watch()
            return
        }
        startMonitor = scope.launch {
            val language = ui.config.language
            refresh().join()
            if (!ui.config.enabled || !ui.canChange()) { stopService(service); return@launch }
            ui = ui.copy(running = true, pauseReason = null)
            watch()
            if (ui.running && language != ui.config.language) {
                runCatching { startService(service.setAction(Monitor.RELABEL)) }
            }
            schedule()
        }
    }

    fun auto(enable: Boolean) = action {
        if (!ui.ready) return@action
        if (!enable) {
            monitor(false)
            stopService(service)
            save(ui.config.copy(enabled = false, manual = null))
            ui = ui.copy(pauseReason = null, status = if (ui.status == R.string.choosing) R.string.disabled else ui.status)
            return@action
        }
        val s = read()
        if (!accept(s)) return@action
        if (!s.allowed) { pause(R.string.need_adb); return@action }
        save(ui.config.copy(enabled = true, manual = null, expected = s.dns))
        ui = ui.copy(pauseReason = null, status = if (ui.status == R.string.unchecked) R.string.choosing else ui.status)
        if (ui.running) schedule()
        else try { startForegroundService(service) }
        catch (_: Exception) { pause(R.string.start_failed) }
    }

    fun edit(transform: (Config) -> Config) = action {
        if (!ui.ready) return@action
        val old = ui.config
        val next = transform(old)
        val c = next.copy(goodWifi = next.lastGood(Route.WIFI), goodBt = next.lastGood(Route.BT))
        save(c)
        if (old.current(ui.dns)?.id != c.current(ui.dns)?.id) invalidate()
        if (old.language != c.language && ui.running) {
            runCatching { startService(service.setAction(Monitor.RELABEL)) }
        }
        if (c.profile(c.rule(ui.route))?.dns != old.profile(old.rule(ui.route))?.dns) schedule()
    }

    fun clearHistory() = edit { it.copy(history = emptyList()) }

    fun importProfiles(base: Config, replacement: Config) = action {
        val c = ui.config
        if (!ui.ready || c.profiles != base.profiles || c.wifi != base.wifi || c.bt != base.bt ||
            c.favoriteOrder != base.favoriteOrder || c.enabled != base.enabled) return@action
        cancelRule()
        invalidate()
        try {
            save(c.copy(profiles = replacement.profiles, wifi = replacement.wifi, bt = replacement.bt,
                favoriteOrder = replacement.favoriteOrder, enabled = false, manual = null,
                goodWifi = null, goodBt = null))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ui = ui.copy(status = R.string.access_error)
            schedule()
            return@action
        }
        monitor(false)
        stopService(service)
        ui = ui.copy(pauseReason = null)
    }

    private fun schedule() {
        cancelRule()
        if (!ui.running || !ui.config.enabled) return
        val n = network ?: run { ui = ui.copy(status = R.string.offline); return }
        val route = ui.route
        if (route != Route.WIFI && route != Route.BT) {
            if (ui.status == R.string.choosing) ui = ui.copy(status = R.string.unchanged)
            return
        }
        val token = ruleId
        pending = scope.launch {
            delay(3000)
            action {
                if (token != ruleId || !ui.running || !ui.config.enabled) return@action
                val s = read()
                if (token != ruleId || !accept(s) || n != s.network || route != s.route) return@action
                val c = ui.config.onRoute(route)
                save(c)
                if (token != ruleId || ui.pendingDns != null) return@action
                val next = c.target(route, s.dns ?: return@action)
                if (next != null) apply(next.dns, s, token)
                else if (ui.status == R.string.choosing) ui = ui.copy(status = R.string.unchanged)
            }
        }
    }

    fun select(dns: Dns): Job = choose(dns, exact = false)
    fun restore(dns: Dns): Job = choose(dns, exact = true)

    private fun choose(dns: Dns, exact: Boolean): Job {
        if (ui.pendingDns == dns) selecting?.takeIf { it.isActive }?.let { return it }
        val token = ++selectId
        cancelRule()
        if (ui.dns?.matches(dns) != true) invalidate()
        ui = ui.copy(pendingDns = dns)
        return action {
            try {
                if (token != selectId || !ui.ready) return@action
                val s = read()
                if (token != selectId || !accept(s)) return@action
                if (!s.allowed) { pause(R.string.need_adb); return@action }
                val current = s.dns ?: return@action
                if (current == dns || (!exact && current.matches(dns))) {
                    if (ui.config.enabled) save(ui.config.copy(manual = s.route))
                    return@action
                }
                apply(dns, s, rule = null)
            } finally {
                if (token == selectId) ui = ui.copy(pendingDns = null)
            }
        }.also { selecting = it }
    }

    private suspend fun apply(dns: Dns, s: Snapshot, rule: Long?) {
        val before = s.dns ?: return
        if (!dns.supported || (dns.mode == STRICT && !validHost(dns.host.orEmpty().lowercase()))) {
            ui = ui.copy(status = R.string.invalid)
            return
        }
        val c = ui.config
        val manual = rule == null
        val choice = selectId
        invalidate()
        // Once the first key is written, finish both keys and recovery metadata even after a new tap.
        val outcome = withContext(Dispatchers.IO) {
            if (rule != null && (cm.activeNetwork != s.network ||
                    cm.getNetworkCapabilities(s.network).route() != s.route || ruleId != rule)) return@withContext null
            val written = runCatching { port.applyDns(dns, before) }.isSuccess
            written to snapshot(cm, port)
        } ?: run { refresh(); return }
        val (written, after) = outcome
        val moved = publish(after)
        val signal = if (manual && choice == selectId && visible) 1 else 0
        val event = ChangeEvent(System.currentTimeMillis(), s.route, c.current(dns)?.id,
            if (manual) "manual" else "rule", if (after.network == null) "offline" else "applied")
        if (!written || after.dns != dns) {
            val external = after.dns != null && after.dns != before && after.dns != dns
            val reason = when {
                external -> R.string.external
                !after.allowed -> R.string.need_adb
                else -> R.string.write_error
            }
            ui = ui.copy(errorFeedback = ui.errorFeedback + signal)
            pause(reason)
            val stopped = if (external) c.copy(enabled = false, manual = null, expected = after.dns) else c
            save(stopped.record(event.copy(result = "write_error")))
            return
        }
        ui = ui.copy(status = R.string.applied, feedback = ui.feedback + signal)
        save(c.copy(previous = before, expected = dns,
            manual = if (manual && c.enabled) s.route else null).record(event))
        if (moved) schedule()
        if (choice == selectId && !moved) beginCheck(event)
        else if (after.network == null) ui = ui.copy(status = R.string.offline)
    }

    fun checkDns() = action {
        if (testing != null || ui.pendingDns != null || !ui.ready) return@action
        if (accept(read())) beginCheck(null)
    }

    private fun beginCheck(event: ChangeEvent?) {
        val target = ui.dns ?: return
        val n = network ?: run { ui = ui.copy(status = R.string.offline, elapsed = null); return }
        val check = Check(++checkId, n, ui.route, target)
        ui = ui.copy(status = R.string.checking, elapsed = null)
        waitingForLink = true
        testing = scope.launch(start = CoroutineStart.LAZY) {
            val matched = withTimeoutOrNull(2000) { protection.first { it?.confirms(target) == true } }
            waitingForLink = false
            val start = SystemClock.elapsedRealtime()
            val ok = if (matched == null) null else try {
                withContext(Dispatchers.IO) { probe(n) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { false }
            val elapsed = SystemClock.elapsedRealtime() - start
            ensureActive()
            action {
                if (check.id != checkId) return@action
                val s = read()
                if (check.id != checkId || !accept(s) || check.id != checkId ||
                    check.network != s.network || check.target != s.dns || check.route != s.route) return@action
                val status = when {
                    matched == null || matched != s.protection -> R.string.unconfirmed
                    ok == null -> R.string.timeout
                    ok -> R.string.working
                    else -> R.string.failed
                }
                testing = null
                watch()
                ui = ui.copy(status = status, elapsed = if (ok == true) elapsed else null)
                var c = ui.config
                if (status == R.string.working) c = c.verified(s.route, target)
                if (event != null && c.history.firstOrNull() == event) {
                    val result = when (status) {
                        R.string.working -> "working"
                        R.string.unconfirmed -> "unconfirmed"
                        R.string.timeout -> "timeout"
                        else -> "failed"
                    }
                    c = c.copy(history = c.history.drop(1)).record(event.copy(result = result))
                }
                save(c)
            }
        }
        watch()
        testing?.start()
    }
}
