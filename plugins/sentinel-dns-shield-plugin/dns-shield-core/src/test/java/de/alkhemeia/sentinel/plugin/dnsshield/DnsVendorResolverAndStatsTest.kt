package de.alkhemeia.sentinel.plugin.dnsshield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

class DnsVendorResolverAndStatsTest {

    @Test
    fun resolver_groupsCuratedVendorsAndFallsBackToEtldPlusOne() {
        val json = """
            {
              "schema_version": 1,
              "vendors": [
                {"id": "google", "name": "Google", "domains": ["doubleclick.net", "app-measurement.com"]},
                {"id": "meta", "name": "Meta", "domains": ["facebook.net"]}
              ]
            }
        """.trimIndent()
        val map = DnsVendorResolver.parseVendorMap(json)

        val g1 = DnsVendorResolver.resolveWithMap("ad.sub.doubleclick.net", map)
        assertEquals("vendor:google", g1.groupKey)
        assertEquals("Google", g1.displayName)
        assertTrue(g1.isCuratedVendor)

        val g2 = DnsVendorResolver.resolveWithMap("app-measurement.com", map)
        assertEquals("vendor:google", g2.groupKey)

        val fb = DnsVendorResolver.resolveWithMap("connect.facebook.net", map)
        assertEquals("Meta", fb.displayName)

        val uk = DnsVendorResolver.resolveWithMap("ads.sub.example.co.uk", map)
        assertEquals("domain:example.co.uk", uk.groupKey)
        assertEquals("example.co.uk", uk.displayName)
        assertFalse(uk.isCuratedVendor)
    }

    @Test
    fun statsStore_appliesBurstDampingAndSeparatesBlockedVsAllowed() {
        var nowMs = 1_700_000_000_000L
        val tmpDir = Files.createTempDirectory("dns_stats_test").toFile()
        val file = File(tmpDir, "stats.json")
        val store = DnsDataValueStatsStore(file) { nowMs }

        val google = DnsVendorResolver.ResolvedVendor("vendor:google", "Google", "doubleclick.net", true)
        val meta = DnsVendorResolver.ResolvedVendor("vendor:meta", "Meta", "facebook.net", true)

        // 3 rapid blocked ad retries within 500ms -> 3 raw, 1 valued
        store.recordObservation(google, DnsShieldStore.CAT_ADS, wasBlocked = true)
        nowMs += 250L
        store.recordObservation(google, DnsShieldStore.CAT_ADS, wasBlocked = true)
        nowMs += 250L
        store.recordObservation(google, DnsShieldStore.CAT_ADS, wasBlocked = true)

        // After 3 seconds -> counts again (2nd valued)
        nowMs += 3_000L
        store.recordObservation(google, DnsShieldStore.CAT_ADS, wasBlocked = true)

        // Allowed tracker for Meta
        store.recordObservation(meta, DnsShieldStore.CAT_TRACKERS, wasBlocked = false)

        store.flushNow()
        val summary = store.querySummary()

        assertEquals(4L, summary.totalRawBlocked)
        assertEquals(1L, summary.totalRawAllowed)
        assertEquals(2 * 0.0003, summary.totalBlockedValue, 1e-9)
        assertEquals(1 * 0.0002, summary.totalAllowedValue, 1e-9)
        assertEquals(160L, summary.totalSavedKb)
        assertEquals(2, summary.rows.size)
        assertEquals("Google", summary.rows[0].displayName)
        assertEquals("Meta", summary.rows[1].displayName)

        // Reload from disk verifies persistence
        val reloaded = DnsDataValueStatsStore(file) { nowMs }
        val reloadedSummary = reloaded.querySummary()
        assertEquals(4L, reloadedSummary.totalRawBlocked)
        assertEquals(1L, reloadedSummary.totalRawAllowed)
        assertEquals(160L, reloadedSummary.totalSavedKb)
        assertEquals(1, reloadedSummary.observedDays)

        // Record another observation on the next day -> observedDays becomes 2
        nowMs += 86_400_000L
        reloaded.recordObservation(google, DnsShieldStore.CAT_ADS, wasBlocked = true)
        assertEquals(2, reloaded.querySummary().observedDays)

        tmpDir.deleteRecursively()
    }

    @Test
    fun formatHelpers_respectLocaleCurrencyAndDataUnits() {
        assertEquals("$1.25", DnsDataValueStatsStore.formatCurrency(1.25, Locale.US))
        assertEquals("1,25 €", DnsDataValueStatsStore.formatCurrency(1.25, Locale.GERMANY))
        assertEquals("512 KB", DnsDataValueStatsStore.formatDataVolume(512L, Locale.US))
        assertEquals("2.0 MB", DnsDataValueStatsStore.formatDataVolume(2048L, Locale.US))
        assertEquals("1.50 GB", DnsDataValueStatsStore.formatDataVolume(1_572_864L, Locale.US))
    }

    @Test
    fun uiBuilder_annualizedProjectionFollowsPeriodRules() {
        val proj = DnsShieldUiBuilder.computeAnnualizedBlockedValue(
            totalBlockedValue = 0.70,
            totalRawRequests = 120L,
            selectedPeriod = DnsDataValueStatsStore.PERIOD_7D,
            observedDays = 7,
        )
        assertEquals(36.5, proj!!, 1e-6)
    }
}
