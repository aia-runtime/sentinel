package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.Executors

/**
 * High-speed in-memory DNS domain filter engine shared between the standalone DNS Shield APK
 * and the embedded GitHub flavor of Sentinel.
 *
 * Precedence:
 * 1. Master switch OFF -> allow
 * 2. User Whitelist (exact or parent domain) -> allow
 * 3. User Blacklist (exact or parent domain) -> block ("custom") [only when allowAdTrackerBlocking = true]
 * 4. Malware list -> block ("malware")
 * 5. Trackers / Ads / Custom URL Lists -> block only when allowAdTrackerBlocking = true;
 *    otherwise observed passively (`wasBlocked = false`) for local transparency.
 */
class DnsShieldEngine(
    context: Context,
    @Volatile
    private var allowAdTrackerBlocking: Boolean = false,
) {

    private val appCtx = context.applicationContext ?: context
    private val store = DnsShieldStore(appCtx)
    private val loaderExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var adsDomains: Set<String> = emptySet()

    @Volatile
    private var trackersDomains: Set<String> = emptySet()

    @Volatile
    private var malwareDomains: Set<String> = emptySet()

    @Volatile
    private var customDomains: Set<String> = emptySet()

    @Volatile
    private var isLoaded: Boolean = false

    fun ensureLoaded() {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            reloadSync()
        }
    }

    fun reloadAsync() {
        loaderExecutor.execute {
            synchronized(this) {
                reloadSync()
            }
        }
    }

    fun reloadSync() {
        adsDomains = loadCategorySet(DnsShieldStore.CAT_ADS)
        trackersDomains = loadCategorySet(DnsShieldStore.CAT_TRACKERS)
        malwareDomains = loadCategorySet(DnsShieldStore.CAT_MALWARE)
        customDomains = if (allowAdTrackerBlocking) loadCustomSets() else emptySet()
        isLoaded = true
    }

    fun isAdTrackerBlockingEnabled(): Boolean = allowAdTrackerBlocking

    fun isActive(): Boolean = store.isMasterEnabled

    fun getTotalRuleCount(): Int {
        ensureLoaded()
        var total = 0
        if (store.isMalwareEnabled) total += malwareDomains.size
        if (allowAdTrackerBlocking) {
            if (store.isAdsEnabled) total += adsDomains.size
            if (store.isTrackersEnabled) total += trackersDomains.size
            total += customDomains.size
            total += store.getBlacklistedDomains().size
        }
        return total
    }

    fun getCategoryRuleCount(categoryId: String): Int {
        ensureLoaded()
        return when (categoryId) {
            DnsShieldStore.CAT_ADS -> adsDomains.size
            DnsShieldStore.CAT_TRACKERS -> trackersDomains.size
            DnsShieldStore.CAT_MALWARE -> malwareDomains.size
            else -> 0
        }
    }

    /**
     * Evaluates [rawDomain] and returns the blocking category (`"malware"`, `"trackers"`, `"ads"`, `"custom"`),
     * or `null` if the domain is allowed.
     */
    fun evaluateDomain(rawDomain: String): String? {
        if (!store.isMasterEnabled) return null
        ensureLoaded()

        val domain = rawDomain.trim().trimEnd('.').lowercase(Locale.US)
        if (domain.isEmpty()) return null

        val whitelist = store.getWhitelistedDomains()
        if (whitelist.isNotEmpty() && matchesDomainOrParent(domain, whitelist)) {
            observeCategoryIfMatched(domain, wasBlocked = false)
            return null
        }

        val fullBlocking = allowAdTrackerBlocking
        if (fullBlocking) {
            val blacklist = store.getBlacklistedDomains()
            if (blacklist.isNotEmpty() && matchesDomainOrParent(domain, blacklist)) {
                store.incrementBlockedCount()
                return DnsShieldStore.CAT_CUSTOM
            }
        }

        if (store.isMalwareEnabled && matchesDomainOrParent(domain, malwareDomains)) {
            store.incrementBlockedCount()
            return DnsShieldStore.CAT_MALWARE
        }
        if (matchesDomainOrParent(domain, trackersDomains)) {
            if (fullBlocking && store.isTrackersEnabled) {
                store.incrementBlockedCount()
                recordDataValue(domain, DnsShieldStore.CAT_TRACKERS, wasBlocked = true)
                return DnsShieldStore.CAT_TRACKERS
            } else {
                recordDataValue(domain, DnsShieldStore.CAT_TRACKERS, wasBlocked = false)
            }
        }
        if (matchesDomainOrParent(domain, adsDomains)) {
            if (fullBlocking && store.isAdsEnabled) {
                store.incrementBlockedCount()
                recordDataValue(domain, DnsShieldStore.CAT_ADS, wasBlocked = true)
                return DnsShieldStore.CAT_ADS
            } else {
                recordDataValue(domain, DnsShieldStore.CAT_ADS, wasBlocked = false)
            }
        }
        if (fullBlocking && customDomains.isNotEmpty() && matchesDomainOrParent(domain, customDomains)) {
            store.incrementBlockedCount()
            return DnsShieldStore.CAT_CUSTOM
        }

        return null
    }

    /** Classifies [rawDomain] against curated tracker/ad lists without blocking (for allowed-query observation). */
    fun observeAllowedDomain(rawDomain: String) {
        ensureLoaded()
        val domain = rawDomain.trim().trimEnd('.').lowercase(Locale.US)
        if (domain.isEmpty()) return
        observeCategoryIfMatched(domain, wasBlocked = false)
    }

    private fun observeCategoryIfMatched(domain: String, wasBlocked: Boolean) {
        when {
            matchesDomainOrParent(domain, trackersDomains) ->
                recordDataValue(domain, DnsShieldStore.CAT_TRACKERS, wasBlocked)
            matchesDomainOrParent(domain, adsDomains) ->
                recordDataValue(domain, DnsShieldStore.CAT_ADS, wasBlocked)
        }
    }

    private fun recordDataValue(domain: String, category: String, wasBlocked: Boolean) {
        try {
            val resolved = DnsVendorResolver.getInstance(appCtx, allowLocalOverride = allowAdTrackerBlocking).resolve(domain)
            DnsDataValueStatsStore.getInstance(appCtx).recordObservation(resolved, category, wasBlocked)
        } catch (_: Exception) {}
    }

    private fun loadCategorySet(categoryId: String): Set<String> {
        val syncedFile = store.syncedListFile(categoryId)
        val result = HashSet<String>(4096)
        try {
            val stream = if (allowAdTrackerBlocking && syncedFile.isFile && syncedFile.length() > 0L) {
                syncedFile.inputStream()
            } else {
                appCtx.assets.open("domain_catalog/domains_${categoryId}.txt")
            }
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val normalized = DnsShieldDomainCatalogNormalizer.normalizeLine(line)
                    if (normalized != null) result.add(normalized)
                    line = reader.readLine()
                }
            }
        } catch (_: Exception) {}
        return result
    }

    private fun loadCustomSets(): Set<String> {
        val result = HashSet<String>()
        for (source in store.getCustomSources()) {
            if (!source.enabled) continue
            val file = store.customListFile(source.id)
            if (!file.isFile) continue
            try {
                file.bufferedReader(Charsets.UTF_8).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        val normalized = DnsShieldDomainCatalogNormalizer.normalizeLine(line)
                        if (normalized != null) result.add(normalized)
                        line = reader.readLine()
                    }
                }
            } catch (_: Exception) {}
        }
        return result
    }

    companion object {
        @Volatile
        private var instance: DnsShieldEngine? = null

        /**
         * Returns the process-wide [DnsShieldEngine] singleton.
         * Defaults fail-closed to Observe-Only (`allowAdTrackerBlocking = false`) unless a caller
         * (such as the GitHub standalone APK service) explicitly passes `allowAdTrackerBlocking = true`.
         */
        fun getInstance(context: Context, allowAdTrackerBlocking: Boolean? = null): DnsShieldEngine {
            val existing = instance
            if (existing != null) {
                if (allowAdTrackerBlocking != null && existing.allowAdTrackerBlocking != allowAdTrackerBlocking) {
                    existing.allowAdTrackerBlocking = allowAdTrackerBlocking
                    existing.isLoaded = false
                }
                return existing
            }
            return synchronized(this) {
                val again = instance
                if (again != null) {
                    if (allowAdTrackerBlocking != null && again.allowAdTrackerBlocking != allowAdTrackerBlocking) {
                        again.allowAdTrackerBlocking = allowAdTrackerBlocking
                        again.isLoaded = false
                    }
                    again
                } else {
                    DnsShieldEngine(context, allowAdTrackerBlocking ?: false).also { instance = it }
                }
            }
        }

        internal fun resetInstanceForTest() {
            synchronized(this) {
                instance = null
            }
        }

        internal fun matchesDomainOrParent(domain: String, set: Set<String>): Boolean {
            if (set.isEmpty()) return false
            if (domain in set) return true
            var dotIdx = domain.indexOf('.')
            while (dotIdx >= 0 && dotIdx < domain.length - 1) {
                val parent = domain.substring(dotIdx + 1)
                if (parent in set) return true
                dotIdx = domain.indexOf('.', dotIdx + 1)
            }
            return false
        }
    }
}
