package ru.wear.dns

import org.junit.Assert.*
import org.junit.Test

class PortabilityTest {
    private val home = Dns(STRICT, "dns.magicdns.ru")
    private val travel = Dns(STRICT, "dns.google")
    private val rules = initial(home).copy(enabled = true)

    @Test fun onlyExplicitTransportsMaySwitch() {
        for (mask in 0..15) {
            fun bit(n: Int) = mask and n != 0
            val route = classifyRoute(bit(1), bit(2), bit(4), bit(8))
            when (mask) {
                1 -> assertEquals(Route.WIFI, route)
                2 -> assertEquals(Route.BT, route)
                else -> assertEquals(KEEP, rules.rule(route))
            }
        }
    }

    @Test fun manualChoiceSurvivesVpnAndLte() {
        val pinned = rules.copy(manual = Route.WIFI)
        assertEquals(pinned, pinned.onRoute(Route.MOBILE).onRoute(Route.VPN).onRoute(Route.WIFI))
        assertNull(pinned.onRoute(Route.BT).manual)
    }

    @Test fun unknownFirmwareModeIsNeverOverwritten() {
        val unknown = Dns("vendor")
        assertNull(rules.copy(expected = unknown).target(Route.BT, unknown))
        val port = object : SettingsPort {
            override fun read() = unknown
            override fun put(modeKey: Boolean, value: String?): Boolean = error("Unexpected write")
        }
        assertThrows(IllegalArgumentException::class.java) { port.applyDns(home, unknown) }
    }

    @Test fun recoveryIsTransportSpecific() {
        val c = rules.verified(Route.WIFI,home).verified(Route.BT,travel)
        assertEquals(travel,c.lastGood(Route.BT))
        assertEquals(home,c.lastGood(Route.WIFI))
        assertNull(c.lastGood(Route.VPN))
        assertNull(c.remove(home.host!!).lastGood(Route.WIFI))
        assertNull(c.copy(profiles=c.profiles.map {
            if (it.dns==home) it.copy(dns=Dns(STRICT,"other.example")) else it
        }).lastGood(Route.WIFI))
    }

    @Test fun languageDoesNotChangeTheSelectedProfile() {
        val c = rules.copy(language="ru")
        assertEquals(rules.target(Route.BT,home),c.target(Route.BT,home))
        assertEquals(rules.current(home),c.copy(language="en").current(home))
    }
}
