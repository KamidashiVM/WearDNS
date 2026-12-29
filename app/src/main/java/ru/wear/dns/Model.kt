package ru.wear.dns

const val STRICT = "hostname"
const val AUTO = "opportunistic"
const val OFF = "off"
const val KEEP = "keep"
enum class Route { WIFI, BT, MOBILE, VPN, OTHER, NONE }

fun classifyRoute(wifi: Boolean, bluetooth: Boolean, mobile: Boolean, vpn: Boolean): Route = when {
    vpn -> Route.VPN
    (wifi && bluetooth) || (mobile && (wifi || bluetooth)) || !(wifi || bluetooth || mobile) -> Route.OTHER
    wifi -> Route.WIFI
    bluetooth -> Route.BT
    else -> Route.MOBILE
}

data class Dns(val mode: String?, val host: String? = null) {
    val supported get() = mode == null || mode == AUTO || mode == OFF || mode == STRICT
    fun matches(other: Dns) = mode == other.mode && (mode != STRICT || host.equals(other.host, true))
}
data class Profile(val id: String, val name: String, val dns: Dns, val star: Boolean = false,
                   val color: Int = 0, val icon: Int = 0)
val defaults = listOf(
    "Bezshansov" to "api.bezshansov.ru", "MagicDNS" to "dns.magicdns.ru",
    "MagicInfo" to "api.magicinfo.art", "DNS AI" to "dns.dns-ai.ru",
    "Cloudflare" to "one.one.one.one", "Google" to "dns.google",
    "AdGuard" to "dns.adguard-dns.com", "Quad9" to "dns.quad9.net"
).mapIndexed { i, (name, host) ->
    Profile(host, name, Dns(STRICT, host), i < 3, i % 5, i % 4)
} + listOf(Profile(AUTO, "Automatic", Dns(AUTO)), Profile(OFF, "Off", Dns(OFF)))

private val domainLabel = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
fun validHost(host: String) = host.length in 3..253 && '.' in host &&
    host.substringAfterLast('.').any { it in 'a'..'z' } &&
    host.split('.').all(domainLabel::matches)

data class ChangeEvent(val at: Long, val route: Route, val profileId: String?,
                       val cause: String, val result: String)

data class Config(
    val profiles: List<Profile> = defaults,
    val wifi: String = KEEP, val bt: String = AUTO,
    val enabled: Boolean = false, val manual: Route? = null,
    val original: Dns? = null, val previous: Dns? = null, val expected: Dns? = null,
    val language: String = "", val goodWifi: Dns? = null, val goodBt: Dns? = null,
    val favoriteOrder: List<String> = emptyList(), val history: List<ChangeEvent> = emptyList()
) {
    fun favorites(): List<Profile> = buildList(3) {
        for (id in favoriteOrder) {
            val p = profile(id) ?: continue
            if (p.star && p !in this) add(p)
            if (size == 3) return@buildList
        }
        for (p in profiles) {
            if (p.star && p !in this) add(p)
            if (size == 3) break
        }
    }

    fun withFavorites(ids: List<String>): Config {
        val order = ids.distinct().filter { profile(it) != null }.take(3)
        return copy(favoriteOrder = order, profiles = profiles.map { p ->
            if (p.star == (p.id in order)) p else p.copy(star = !p.star)
        })
    }
    fun lastGood(route: Route) = when(route) {
        Route.WIFI -> goodWifi
        Route.BT -> goodBt
        else -> null
    }?.takeIf { current(it) != null }
    fun verified(route: Route, dns: Dns) = when(route) {
        Route.WIFI -> copy(goodWifi = dns)
        Route.BT -> copy(goodBt = dns)
        else -> this
    }
    fun profile(id: String) = profiles.find { it.id == id }
    fun current(dns: Dns?) = profiles.find { dns?.matches(it.dns) == true }
    fun rule(route: Route) = when(route) { Route.WIFI -> wifi; Route.BT -> bt; else -> KEEP }
    fun onRoute(route: Route): Config {
        if (route != Route.WIFI && route != Route.BT) return this
        return when(manual) {
            null, route -> this
            Route.WIFI, Route.BT -> copy(manual = null)
            else -> copy(manual = route)
        }
    }
    fun target(route: Route, actual: Dns): Profile? {
        if (!actual.supported || !enabled || manual != null || expected != actual) return null
        return profile(rule(route))?.takeUnless { actual.matches(it.dns) }
    }
    fun remove(id: String, replacement: String = KEEP): Config {
        val removing = profile(id)?.takeIf { it.dns.mode == STRICT } ?: return this
        val next = replacement.takeIf { it != id && profile(it) != null } ?: KEEP
        return copy(profiles = profiles - removing, favoriteOrder = favoriteOrder - id,
            wifi = if (wifi == id) next else wifi, bt = if (bt == id) next else bt,
            goodWifi = goodWifi?.takeUnless { it.matches(removing.dns) },
            goodBt = goodBt?.takeUnless { it.matches(removing.dns) })
    }
}

fun initial(dns: Dns): Config {
    val imported = if (dns.mode == STRICT && !dns.host.isNullOrBlank() &&
        defaults.none { it.dns.matches(dns) }) listOf(Profile("import", "My DNS", dns)) else emptyList()
    val config = Config(profiles = imported + defaults, original = dns, expected = dns)
    return config.copy(wifi = config.current(dns)?.id ?: KEEP)
}

interface SettingsPort {
    fun read(): Dns
    fun put(modeKey: Boolean, value: String?): Boolean
}

fun SettingsPort.applyDns(next: Dns, before: Dns): Dns {
    require(next.supported && before.supported)
    var last = before
    fun set(mode: Boolean, value: String?) {
        val updated = if (mode) last.copy(mode = value) else last.copy(host = value)
        if (updated == last) return
        check(read() == last && put(mode, value))
        last = updated
    }
    try {
        if (next.mode == STRICT) set(false, next.host)
        set(true, next.mode)
        if (next.mode != STRICT) set(false, next.host)
        return read().also { check(it == next) }
    } catch (e: Exception) {
        // Reverse only our writes, rechecking ownership before each key.
        if (last != before) runCatching {
            if (next.mode == STRICT) set(true, before.mode)
            set(false, before.host)
            if (next.mode != STRICT) set(true, before.mode)
        }.exceptionOrNull()?.let(e::addSuppressed)
        throw e
    }
}
