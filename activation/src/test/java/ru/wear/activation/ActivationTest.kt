package ru.wear.activation

import org.junit.Assert.*
import org.junit.Test

class ActivationTest {
    @Test fun connectionAndPairingPortsDiffer() {
        assertTrue(validEntry(31000,41000,"012345"))
        assertFalse(validEntry(31000,31000,"123456"))
        assertFalse(validEntry(31000,65536,"123456"))
        assertFalse(validEntry(22,31000,"123456"))
    }
    @Test fun onlySixAsciiDigits() {
        for (invalid in listOf("","12345","1234567","123 45","abcdef","１２３４５６"))
            assertFalse(validEntry(31000,41000,invalid))
    }
    @Test fun privateAddressesOnly() {
        listOf("192.168.1.1","172.16.0.4","172.31.254.1","10.0.0.2").forEach { assertTrue(localIp(it)) }
        listOf("127.0.0.1","localhost","172.32.0.1","8.8.8.8","10.0.0.300","192.168.0.01",
            "10.1","192.168.1.1:42","10.0.0.2/24").forEach { assertFalse(localIp(it)) }
    }
}
