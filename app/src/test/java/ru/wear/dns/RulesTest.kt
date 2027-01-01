package ru.wear.dns

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private val wifi = Dns(STRICT,"api.bezshansov.ru")
    private val bt = Dns(AUTO)
    private val c = initial(wifi).copy(enabled=true)

    @Test fun profiles() {
        assertEquals(10, defaults.size)
        assertEquals(10,defaults.distinctBy { it.id }.size)
        for (host in listOf("dns.magicdns.ru","api.magicinfo.art","dns.dns-ai.ru")) {
            assertNotNull(c.current(Dns(STRICT,host)))
        }
        defaults.mapNotNull { it.dns.host }.forEach { assertTrue(validHost(it)) }
    }
    @Test fun invalidHosts() {
        listOf("https://dns.google","1.1.1.1","host:853","a..b","a-.b","a.b/","a.b\\","dns","a.b c","a."+"a".repeat(64))
            .forEach { assertFalse(it,validHost(it)) }
    }
    @Test fun importIsUnique() {
        assertEquals(10,initial(wifi).profiles.size)
        val custom = Dns(STRICT,"dns.example.com")
        assertEquals(custom,initial(custom).profile("import")?.dns)
        assertEquals(custom,initial(custom).original)
    }
    @Test fun roundTrip() {
        assertNull(c.target(Route.WIFI,wifi))
        assertEquals(bt,c.target(Route.BT,wifi)?.dns)
        assertEquals(wifi,c.copy(expected=bt).target(Route.WIFI,bt)?.dns)
    }
    @Test fun noWrites() {
        assertNull(c.target(Route.NONE,wifi))
        assertNull(c.target(Route.OTHER,wifi))
        assertNull(c.copy(enabled=false).target(Route.BT,wifi))
        assertNull(c.copy(bt=KEEP).target(Route.BT,wifi))
        assertNull(c.copy(bt=c.wifi).target(Route.BT,wifi))
    }
    @Test fun externalChange() { assertNull(c.target(Route.BT,Dns(OFF))) }
    @Test fun manualPriority() {
        val pinned = c.copy(manual=Route.BT).onRoute(Route.NONE).onRoute(Route.BT)
        assertNull(pinned.target(Route.BT,wifi))
        assertEquals(Route.BT,pinned.onRoute(Route.OTHER).manual)
        assertNull(pinned.onRoute(Route.WIFI).manual)
    }
    @Test fun removingAssignedProfile() {
        val next = c.remove(c.wifi)
        assertEquals(KEEP,next.wifi)
        assertEquals(AUTO,next.bt)
    }
    private class Fake(var dns: Dns, val failMode: Boolean = false) : SettingsPort {
        val writes = mutableListOf<Boolean>()
        override fun read() = dns
        override fun put(modeKey: Boolean, value: String?): Boolean {
            writes.add(modeKey)
            if (modeKey && failMode) return false
            dns = if (modeKey) dns.copy(mode=value) else dns.copy(host=value)
            return true
        }
    }
    @Test fun orderAndRestoration() {
        val original = Dns(null,null)
        val f = Fake(original)
        assertEquals(wifi,f.applyDns(wifi,original))
        assertEquals(listOf(false,true), f.writes)
        assertEquals(original,f.applyDns(original,wifi))
        assertEquals(listOf(false,true,true,false),f.writes)
    }
    @Test fun failedSecondKey() {
        val f = Fake(bt,true)
        assertThrows(IllegalStateException::class.java) { f.applyDns(wifi,bt) }
        assertEquals(bt,f.dns)
    }
    @Test fun skipStaleWrites() {
        val f = Fake(Dns(OFF))
        assertThrows(IllegalStateException::class.java) { f.applyDns(wifi,bt) }
        assertTrue(f.writes.isEmpty())
    }

    @Test fun unchangedSettingsRequireNoWrites() {
        val port = Fake(wifi)
        assertEquals(wifi, port.applyDns(wifi, wifi))
        assertTrue(port.writes.isEmpty())
    }

    @Test fun failedHostClearRestoresStrictMode() {
        val port = object : SettingsPort {
            var dns = wifi
            override fun read() = dns
            override fun put(modeKey: Boolean, value: String?): Boolean {
                if (!modeKey) return false
                dns = dns.copy(mode = value)
                return true
            }
        }
        assertThrows(IllegalStateException::class.java) { port.applyDns(bt, wifi) }
        assertEquals(wifi, port.dns)
    }

    @Test fun externalChangeBetweenWritesSurvivesRollback() {
        val external = Dns(STRICT, "other.example")
        val port = object : SettingsPort {
            var dns = bt
            var writes = 0
            override fun read() = dns
            override fun put(modeKey: Boolean, value: String?): Boolean {
                writes++
                // Another settings client takes over immediately after the host write.
                dns = external
                return true
            }
        }
        assertThrows(IllegalStateException::class.java) { port.applyDns(wifi, bt) }
        assertEquals(1, port.writes)
        assertEquals(external, port.dns)
    }
}
