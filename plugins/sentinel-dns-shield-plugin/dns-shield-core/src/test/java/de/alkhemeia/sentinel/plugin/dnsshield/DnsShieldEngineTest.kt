package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class DnsShieldEngineTest {

    @Test
    fun normalizeLine_handlesPlainHostsAndAdGuard() {
        assertEquals("ads.example.com", DnsShieldDomainCatalogNormalizer.normalizeLine("ads.example.com"))
        assertEquals("tracker.example.org", DnsShieldDomainCatalogNormalizer.normalizeLine("0.0.0.0 tracker.example.org # comment"))
        assertEquals("banner.test.net", DnsShieldDomainCatalogNormalizer.normalizeLine("||banner.test.net^\$third-party"))
        assertNull(DnsShieldDomainCatalogNormalizer.normalizeLine("# pure comment"))
        assertNull(DnsShieldDomainCatalogNormalizer.normalizeLine("@@||whitelist.example.com^"))
        assertNull(DnsShieldDomainCatalogNormalizer.normalizeLine("127.0.0.1 localhost"))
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
        assertTrue(DnsShieldDomainCatalogUpdater.isValidCustomHttpsUrl("https://raw.githubusercontent.com/aia-runtime/sentinel/main/domain_catalog/ads.txt"))
        assertFalse(DnsShieldDomainCatalogUpdater.isValidCustomHttpsUrl("http://example.com/list.txt"))
        assertFalse(DnsShieldDomainCatalogUpdater.isValidCustomHttpsUrl("https://localhost/list.txt"))
        assertFalse(DnsShieldDomainCatalogUpdater.isValidCustomHttpsUrl("https://127.0.0.1/list.txt"))
        assertFalse(DnsShieldDomainCatalogUpdater.isValidCustomHttpsUrl("https://192.168.1.1/list.txt"))
    }

    @Test
    fun migrateLegacyBlocklistsDir_preservesCustomAndCuratedListsWithoutOverwritingNewer() {
        val root = Files.createTempDirectory("dns_shield_store_mig_").toFile()
        try {
            val legacyDir = File(root, "dns_shield_blocklists").apply { mkdirs() }
            File(legacyDir, "sentinel_ads.txt").writeText("legacy-ad.example\n")
            File(legacyDir, "sentinel_trackers.txt").writeText("legacy-tracker.example\n")
            File(legacyDir, "sentinel_malware.txt").writeText("legacy-malware.example\n")
            File(legacyDir, "sentinel_vendors.json").writeText("""{"vendors":[]}""")
            File(legacyDir, "custom_src-1.txt").writeText("custom-block.example\n")

            // Pre-populate a newer domains_ads.txt (non-empty) and an empty domains_trackers.txt
            val targetDir = File(root, "dns_shield_catalog").apply { mkdirs() }
            File(targetDir, "domains_ads.txt").writeText("newer-ad.example\n")
            File(targetDir, "domains_trackers.txt").writeText("")

            DnsShieldStore.migrateLegacyCatalogDir(root)

            assertFalse(legacyDir.exists())
            assertEquals("newer-ad.example\n", File(targetDir, "domains_ads.txt").readText())
            assertEquals("legacy-tracker.example\n", File(targetDir, "domains_trackers.txt").readText())
            assertEquals("legacy-malware.example\n", File(targetDir, "domains_malware.txt").readText())
            assertEquals("""{"vendors":[]}""", File(targetDir, "vendors.json").readText())
            assertEquals("custom-block.example\n", File(targetDir, "custom_src-1.txt").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun migrateLegacyCatalogDir_handlesConcurrentInvocationsSafely() {
        val root = Files.createTempDirectory("dns_shield_store_mig_conc_").toFile()
        val threadCount = 8
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(threadCount)
        try {
            val legacyDir = File(root, "dns_shield_blocklists").apply { mkdirs() }
            File(legacyDir, "sentinel_ads.txt").writeText("legacy-ad.example\n")
            File(legacyDir, "sentinel_trackers.txt").writeText("legacy-tracker.example\n")
            File(legacyDir, "sentinel_vendors.json").writeText("""{"vendors":[]}""")

            repeat(threadCount) {
                executor.execute {
                    try {
                        startLatch.await(5, TimeUnit.SECONDS)
                        DnsShieldStore.migrateLegacyCatalogDir(root)
                    } finally {
                        doneLatch.countDown()
                    }
                }
            }
            startLatch.countDown()
            assertTrue(doneLatch.await(15, TimeUnit.SECONDS))

            val targetDir = File(root, "dns_shield_catalog")
            assertFalse(legacyDir.exists())
            assertEquals("legacy-ad.example\n", File(targetDir, "domains_ads.txt").readText())
            assertEquals("legacy-tracker.example\n", File(targetDir, "domains_trackers.txt").readText())
            assertEquals("""{"vendors":[]}""", File(targetDir, "vendors.json").readText())
        } finally {
            executor.shutdownNow()
            root.deleteRecursively()
        }
    }

    @Test
    fun loadVendorsJsonFrom_ignoresLocalOverridesWhenDisallowed() {
        val root = Files.createTempDirectory("dns_vendor_override_").toFile()
        try {
            val catalogDir = File(root, "domain_catalog").apply { mkdirs() }
            File(catalogDir, "vendors.json").writeText("""{"vendors":[{"id":"local","name":"Local","domains":["a.example"]}]}""")
            val legacyDir = File(root, "blocklists").apply { mkdirs() }
            File(legacyDir, "sentinel_vendors.json").writeText("""{"vendors":[{"id":"legacy","name":"Legacy","domains":["a.example"]}]}""")

            val bundled = """{"vendors":[{"id":"bundled","name":"Bundled","domains":["a.example"]}]}"""
            val playResult = DnsVendorResolver.loadVendorsJsonFrom(
                filesDir = root,
                allowLocalOverride = false,
                openAsset = { bundled.byteInputStream(Charsets.UTF_8) },
            )
            assertEquals(bundled, playResult)

            val githubResult = DnsVendorResolver.loadVendorsJsonFrom(
                filesDir = root,
                allowLocalOverride = true,
                openAsset = { bundled.byteInputStream(Charsets.UTF_8) },
            )
            assertTrue(githubResult!!.contains("\"id\":\"local\""))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun getInstance_withoutAllowLocalOverridePreservesExistingPlayConfiguration() {
        val dummyContext: Context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        DnsVendorResolver.resetInstanceForTest()
        try {
            val playResolver = DnsVendorResolver.getInstance(dummyContext, allowLocalOverride = false)
            assertFalse(playResolver.isAllowLocalOverrideEnabled())

            // Subsequent call omitting allowLocalOverride must preserve false rather than flipping to true
            val defaultCallResolver = DnsVendorResolver.getInstance(dummyContext)
            assertSame(playResolver, defaultCallResolver)
            assertFalse(defaultCallResolver.isAllowLocalOverrideEnabled())

            // Explicit override to true must still take effect when requested
            val explicitTrueResolver = DnsVendorResolver.getInstance(dummyContext, allowLocalOverride = true)
            assertSame(playResolver, explicitTrueResolver)
            assertTrue(explicitTrueResolver.isAllowLocalOverrideEnabled())
        } finally {
            DnsVendorResolver.resetInstanceForTest()
        }
    }

    @Test
    fun dnsShieldEngine_defaultsFailClosedToObserveOnlyUntilExplicitlyEnabled() {
        val dummyContext: Context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        DnsShieldEngine.resetInstanceForTest()
        try {
            val defaultEngine = DnsShieldEngine.getInstance(dummyContext)
            assertFalse(defaultEngine.isAdTrackerBlockingEnabled())

            val githubEngine = DnsShieldEngine.getInstance(dummyContext, allowAdTrackerBlocking = true)
            assertSame(defaultEngine, githubEngine)
            assertTrue(githubEngine.isAdTrackerBlockingEnabled())
        } finally {
            DnsShieldEngine.resetInstanceForTest()
        }
    }

    @Test
    fun dataValueStatsStore_exportAndMergeSnapshotIsLosslessAndIdempotent() {
        val dir = Files.createTempDirectory("dv-migration-test").toFile()
        try {
            val fixedClock = { 1_766_800_000_000L } // 2025-12-27 UTC
            val sourceStore = DnsDataValueStatsStore(File(dir, "source.json"), clockMs = fixedClock)
            val vendor = DnsVendorResolver.ResolvedVendor(
                groupKey = "google",
                displayName = "Google",
                rootDomain = "doubleclick.net",
                isCuratedVendor = true,
            )
            sourceStore.recordObservation(vendor, DnsShieldStore.CAT_ADS, wasBlocked = false)
            sourceStore.flushNow()

            val exported = sourceStore.exportSnapshotJson()
            val targetStore = DnsDataValueStatsStore(File(dir, "target.json"), clockMs = fixedClock)
            assertTrue(targetStore.mergeFromSnapshotJson(exported))
            // Second merge of the exact same snapshot must be a no-op (no double-counting)
            assertFalse(targetStore.mergeFromSnapshotJson(exported))

            val summary = targetStore.querySummary()
            assertEquals(1L, summary.totalRawAllowed)
            assertEquals(0L, summary.totalRawBlocked)
            assertEquals(1, summary.rows.size)
            assertEquals("Google", summary.rows[0].displayName)
        } finally {
            dir.deleteRecursively()
        }
    }
}
