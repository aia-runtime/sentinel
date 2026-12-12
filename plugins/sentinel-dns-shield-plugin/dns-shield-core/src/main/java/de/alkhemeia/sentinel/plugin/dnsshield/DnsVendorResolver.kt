package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Resolves DNS domains to curated top ad/tracker vendors (from GitHub-synced or bundled
 * `sentinel_vendors.json`), falling back cleanly to the registrable root domain (eTLD+1).
 */
class DnsVendorResolver(context: Context) {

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

    fun reload() {
        val parsed = loadVendorsJson()
        domainToVendor = parseVendorMap(parsed)
        isLoaded = true
    }

    fun resolve(rawDomain: String): ResolvedVendor {
        ensureLoaded()
        return resolveWithMap(rawDomain, domainToVendor)
    }

    private fun loadVendorsJson(): String? {
        val candidates = listOf(
            File(File(appCtx.filesDir, "blocklists"), "sentinel_vendors.json"),
            DnsShieldStore(appCtx).syncedVendorsFile(),
        )
        for (file in candidates) {
            if (file.isFile && file.length() > 0L) {
                try {
                    return file.readText(Charsets.UTF_8)
                } catch (_: Exception) {}
            }
        }
        return try {
            appCtx.assets.open("blocklists/sentinel_vendors.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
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

        fun getInstance(context: Context): DnsVendorResolver =
            instance ?: synchronized(this) {
                instance ?: DnsVendorResolver(context).also { instance = it }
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
