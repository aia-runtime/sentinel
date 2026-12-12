package de.alkhemeia.sentinel.plugin.dnsshield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsShieldEngineTest {

    @Test
    fun normalizeLine_handlesPlainHostsAndAdGuard() {
        assertEquals("ads.example.com", DnsShieldBlocklistNormalizer.normalizeLine("ads.example.com"))
        assertEquals("tracker.example.org", DnsShieldBlocklistNormalizer.normalizeLine("0.0.0.0 tracker.example.org # comment"))
        assertEquals("banner.test.net", DnsShieldBlocklistNormalizer.normalizeLine("||banner.test.net^\$third-party"))
        assertNull(DnsShieldBlocklistNormalizer.normalizeLine("# pure comment"))
        assertNull(DnsShieldBlocklistNormalizer.normalizeLine("@@||whitelist.example.com^"))
        assertNull(DnsShieldBlocklistNormalizer.normalizeLine("127.0.0.1 localhost"))
    }

    @Test
    fun matchesDomainOrParent_matchesSubdomainsWithoutFalsePositives() {
        val blocked = setOf("doubleclick.net", "tracking.example.com")
        assertTrue(DnsShieldEngine.matchesDomainOrParent("doubleclick.net", blocked))
        assertTrue(DnsShieldEngine.matchesDomainOrParent("ad.sub.doubleclick.net", blocked))
        assertTrue(DnsShieldEngine.matchesDomainOrParent("a.tracking.example.com", blocked))
        assertFalse(DnsShieldEngine.matchesDomainOrParent("notdoubleclick.net", blocked))
        assertFalse(DnsShieldEngine.matchesDomainOrParent("example.com", blocked))
    }

    @Test
    fun customHttpsUrlValidator_rejectsHttpAndLocalhost() {
        assertTrue(DnsShieldBlocklistUpdater.isValidCustomHttpsUrl("https://raw.githubusercontent.com/aia-runtime/sentinel/main/blocklists/ads.txt"))
        assertFalse(DnsShieldBlocklistUpdater.isValidCustomHttpsUrl("http://example.com/list.txt"))
        assertFalse(DnsShieldBlocklistUpdater.isValidCustomHttpsUrl("https://localhost/list.txt"))
        assertFalse(DnsShieldBlocklistUpdater.isValidCustomHttpsUrl("https://127.0.0.1/list.txt"))
        assertFalse(DnsShieldBlocklistUpdater.isValidCustomHttpsUrl("https://192.168.1.1/list.txt"))
    }
}
