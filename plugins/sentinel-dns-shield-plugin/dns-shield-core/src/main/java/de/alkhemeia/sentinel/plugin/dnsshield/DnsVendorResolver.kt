package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import androidx.annotation.VisibleForTesting
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.Locale

/**
 * Resolves DNS domains to curated top ad/tracker vendors (from GitHub-synced or bundled
 * `vendors.json`), falling back cleanly to the registrable root domain (eTLD+1).
 */
class DnsVendorResolver(
    context: Context,
    @Volatile
    private var allowLocalOverride: Boolean = true,
) {

    data class ResolvedVendor(
        val groupKey: String,
        val displayName: String,
        val rootDomain: String,
        val isCuratedVendor: Boolean,
    )

    internal data class VendorInfo(val id: String, val name: String)

    private val appCtx = context.applicationContext ?: context

    @Volatile
    private var domainToVendor: Map<String, VendorInfo> = emptyMap()

    @Volatile
    private var isLoaded: Boolean = false

    fun ensureLoaded() {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            reload()
        }
    }

    @Synchronized
    fun reload() {
        val parsed = loadVendorsJson()
        domainToVendor = parseVendorMap(parsed)
        isLoaded = true
    }

    /**
     * Updates whether local synced files may override bundled assets and invalidates the cache if changed.
     *
     * @param allow True to permit local overrides; false to load exclusively from bundled assets.
     */
    internal fun updateAllowLocalOverride(allow: Boolean) {
        if (allowLocalOverride == allow) return
        synchronized(this) {
            if (allowLocalOverride != allow) {
                allowLocalOverride = allow
                isLoaded = false
            }
        }
    }

    internal fun isAllowLocalOverrideEnabled(): Boolean = allowLocalOverride

    fun resolve(rawDomain: String): ResolvedVendor {
        ensureLoaded()
        return resolveWithMap(rawDomain, domainToVendor)
    }

    internal fun loadVendorsJson(): String? = loadVendorsJsonFrom(
        filesDir = appCtx.filesDir,
        allowLocalOverride = allowLocalOverride,
        openAsset = { appCtx.assets.open("domain_catalog/vendors.json") },
    )

    companion object {
        internal fun loadVendorsJsonFrom(
            filesDir: File,
            allowLocalOverride: Boolean,
            openAsset: () -> InputStream,
        ): String? {
            if (allowLocalOverride) {
                DnsShieldStore.migrateLegacyCatalogDir(filesDir)
                val candidates = listOf(
                    File(File(filesDir, "domain_catalog"), "vendors.json"),
                    File(File(filesDir, "dns_shield_catalog"), "vendors.json"),
                    // Legacy fallback path (removed once migrated)
                    File(File(filesDir, "blocklists"), "sentinel_vendors.json"),
                )
                for (file in candidates) {
                    if (file.isFile && file.length() > 0L) {
                        try {
                            return file.readText(Charsets.UTF_8)
                        } catch (_: Exception) {}
                    }
                }
            }
            return try {
                openAsset()
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            } catch (_: Exception) {
                null
            }
        }
        private val TWO_LABEL_PUBLIC_SUFFIXES = setOf(
            "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk",
            "com.au", "net.au", "org.au",
            "com.br", "net.br", "org.br",
            "co.jp", "ne.jp", "or.jp",
            "co.nz", "co.in", "net.in",
            "com.mx", "com.tr", "com.cn", "com.tw", "com.hk", "com.sg",
            "co.kr", "co.za", "co.il", "co.id",
        )

        @Volatile
        private var instance: DnsVendorResolver? = null

        fun getInstance(context: Context, allowLocalOverride: Boolean? = null): DnsVendorResolver {
            val existing = instance
            if (existing != null) {
                if (allowLocalOverride != null) existing.updateAllowLocalOverride(allowLocalOverride)
                return existing
            }
            return synchronized(this) {
                instance?.also {
                    if (allowLocalOverride != null) it.updateAllowLocalOverride(allowLocalOverride)
                } ?: DnsVendorResolver(context, allowLocalOverride ?: true).also { instance = it }
            }
        }

        @VisibleForTesting
        fun resetInstanceForTest() {
            synchronized(this) {
                instance = null
            }
        }

        internal fun parseVendorMap(rawJson: String?): Map<String, VendorInfo> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            val map = HashMap<String, VendorInfo>(256)
            try {
                val root = JSONObject(rawJson)
                val arr = root.optJSONArray("vendors") ?: return emptyMap()
                for (i in 0 until arr.length()) {
                    val v = arr.optJSONObject(i) ?: continue
                    val id = v.optString("id", "").trim().lowercase(Locale.US)
                    val name = v.optString("name", "").trim()
                    val domains = v.optJSONArray("domains") ?: continue
                    if (id.isEmpty() || name.isEmpty()) continue
                    val info = VendorInfo(id = id, name = name)
                    for (j in 0 until domains.length()) {
                        val dom = domains.optString(j, "").trim().trimEnd('.').lowercase(Locale.US)
                        if (dom.isNotEmpty()) {
                            map[dom] = info
                        }
                    }
                }
            } catch (_: Exception) {}
            return map
        }

        internal fun resolveWithMap(rawDomain: String, map: Map<String, VendorInfo>): ResolvedVendor {
            val domain = rawDomain.trim().trimEnd('.').lowercase(Locale.US)
            val root = extractRegistrableDomain(domain)
            // Walk domain and all parent suffixes against curated vendor map
            var candidate = domain
            while (candidate.isNotEmpty()) {
                val hit = map[candidate]
                if (hit != null) {
                    return ResolvedVendor(
                        groupKey = "vendor:${hit.id}",
                        displayName = hit.name,
                        rootDomain = root,
                        isCuratedVendor = true,
                    )
                }
                val dot = candidate.indexOf('.')
                candidate = if (dot >= 0 && dot < candidate.length - 1) candidate.substring(dot + 1) else ""
            }
            return ResolvedVendor(
                groupKey = "domain:$root",
                displayName = root,
                rootDomain = root,
                isCuratedVendor = false,
            )
        }

        /** Extracts registrable root domain (eTLD+1), handling common 2-label public suffixes. */
        fun extractRegistrableDomain(rawDomain: String): String {
            val clean = rawDomain.trim().trimEnd('.').lowercase(Locale.US)
            if (clean.isEmpty()) return ""
            val labels = clean.split('.').filter { it.isNotEmpty() }
            if (labels.size <= 2) return clean
            val lastTwo = "${labels[labels.size - 2]}.${labels[labels.size - 1]}"
            return if (lastTwo in TWO_LABEL_PUBLIC_SUFFIXES && labels.size >= 3) {
                "${labels[labels.size - 3]}.$lastTwo"
            } else {
                lastTwo
            }
        }
    }
}
