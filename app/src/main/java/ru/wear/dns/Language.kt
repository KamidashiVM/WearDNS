package ru.wear.dns

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

fun Context.localized(code: String): Context {
    if (code.isEmpty()) return this
    val config = Configuration(resources.configuration)
    config.setLocale(Locale.forLanguageTag(code))
    return createConfigurationContext(config)
}

fun Context.routeName(route: Route, compact: Boolean = false) = getString(when (route) {
    Route.WIFI -> R.string.wifi
    Route.BT -> R.string.bt
    Route.MOBILE -> if (compact) R.string.mobile_short else R.string.mobile
    Route.VPN -> R.string.vpn
    Route.OTHER -> R.string.other
    Route.NONE -> R.string.offline
})

fun Context.dnsName(dns: Dns): String = when (dns.mode) {
    STRICT -> dns.host ?: getString(R.string.no_domain)
    AUTO -> getString(R.string.automatic)
    OFF -> getString(R.string.off)
    null -> getString(R.string.unspecified)
    else -> getString(R.string.unsupported)
}

fun Context.title(p: Profile): String = when {
    p.id == AUTO || p.id == OFF -> dnsName(p.dns)
    p.id == "import" && p.name in setOf("Мой DNS","My DNS") -> getString(R.string.my_dns)
    else -> p.name
}

fun Ui.canChange() = ready && allowed && dns?.supported == true
fun Ui.issue() = when {
    dns == null -> R.string.read_failed
    !dns.supported -> R.string.unsupported
    else -> R.string.grant
}
