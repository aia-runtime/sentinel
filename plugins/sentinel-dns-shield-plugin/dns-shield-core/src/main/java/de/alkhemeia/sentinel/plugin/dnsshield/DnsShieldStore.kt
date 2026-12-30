package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local persistent configuration & state store for the DNS Shield plugin.
 * Completely self-contained (zero dependency on Sentinel Core internal stores).
 */
class DnsShieldStore(context: Context) {

    private val appCtx = context.applicationContext ?: context
    private val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class CustomSource(
        val id: String,
        val name: String,
        val url: String,
        val enabled: Boolean,
        val domainCount: Int,
        val lastUpdatedMs: Long,
        val lastError: String?,
    )

    var isMasterEnabled: Boolean
        get() = prefs.getBoolean(KEY_MASTER_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_MASTER_ENABLED, value) }

    var isAdsEnabled: Boolean
        get() = prefs.getBoolean(KEY_CAT_ADS, true)
        set(value) = prefs.edit { putBoolean(KEY_CAT_ADS, value) }

    var isTrackersEnabled: Boolean
        get() = prefs.getBoolean(KEY_CAT_TRACKERS, true)
        set(value) = prefs.edit { putBoolean(KEY_CAT_TRACKERS, value) }

    var isMalwareEnabled: Boolean
        get() = prefs.getBoolean(KEY_CAT_MALWARE, true)
        set(value) = prefs.edit { putBoolean(KEY_CAT_MALWARE, value) }

    var isAutoSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SYNC, false)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_SYNC, value) }

    var notifyMasterEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY_MASTER, true)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFY_MASTER, value) }

    var notifyMode: String
        get() = prefs.getString(KEY_NOTIFY_MODE, NOTIFY_MODE_SILENT) ?: NOTIFY_MODE_SILENT
        set(value) = prefs.edit { putString(KEY_NOTIFY_MODE, value) }

    var notifySoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY_SOUND, false)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFY_SOUND, value) }

    var lastSyncMs: Long
        get() = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_SYNC_MS, value) }

    var blockedCount: Long
        get() = prefs.getLong(KEY_BLOCKED_COUNT, 0L)
        set(value) = prefs.edit { putLong(KEY_BLOCKED_COUNT, value) }

    fun incrementBlockedCount() {
        prefs.edit { putLong(KEY_BLOCKED_COUNT, blockedCount + 1L) }
    }

    fun isCategoryEnabled(categoryId: String): Boolean = when (categoryId) {
        CAT_ADS -> isAdsEnabled
        CAT_TRACKERS -> isTrackersEnabled
        CAT_MALWARE -> isMalwareEnabled
        else -> false
    }

    fun setCategoryEnabled(categoryId: String, enabled: Boolean) {
        when (categoryId) {
            CAT_ADS -> isAdsEnabled = enabled
            CAT_TRACKERS -> isTrackersEnabled = enabled
            CAT_MALWARE -> isMalwareEnabled = enabled
        }
    }

    fun getWhitelistedDomains(): Set<String> =
        prefs.getStringSet(KEY_WHITELIST, emptySet())?.toSet() ?: emptySet()

    fun addWhitelistedDomain(raw: String): Boolean {
        val domain = DnsShieldDomainCatalogNormalizer.normalizeDomainInput(raw) ?: return false
        val nextWhite = getWhitelistedDomains().toMutableSet().apply { add(domain) }
        val nextBlack = getBlacklistedDomains().toMutableSet().apply { remove(domain) }
        prefs.edit {
            putStringSet(KEY_WHITELIST, nextWhite)
            putStringSet(KEY_BLACKLIST, nextBlack)
        }
        return true
    }

    fun removeWhitelistedDomain(domain: String) {
        val next = getWhitelistedDomains().toMutableSet().apply { remove(domain) }
        prefs.edit { putStringSet(KEY_WHITELIST, next) }
    }

    fun getBlacklistedDomains(): Set<String> =
        prefs.getStringSet(KEY_BLACKLIST, emptySet())?.toSet() ?: emptySet()

    fun addBlacklistedDomain(raw: String): Boolean {
        val domain = DnsShieldDomainCatalogNormalizer.normalizeDomainInput(raw) ?: return false
        val nextBlack = getBlacklistedDomains().toMutableSet().apply { add(domain) }
        val nextWhite = getWhitelistedDomains().toMutableSet().apply { remove(domain) }
        prefs.edit {
            putStringSet(KEY_BLACKLIST, nextBlack)
            putStringSet(KEY_WHITELIST, nextWhite)
        }
        return true
    }

    fun removeBlacklistedDomain(domain: String) {
        val next = getBlacklistedDomains().toMutableSet().apply { remove(domain) }
        prefs.edit { putStringSet(KEY_BLACKLIST, next) }
    }

    fun resetAllExceptions() {
        prefs.edit {
            remove(KEY_WHITELIST)
            remove(KEY_BLACKLIST)
        }
    }

    fun getCustomSources(): List<CustomSource> {
        val raw = prefs.getString(KEY_CUSTOM_SOURCES, null) ?: return emptyList()
        val list = mutableListOf<CustomSource>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    CustomSource(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        url = obj.optString("url"),
                        enabled = obj.optBoolean("enabled", true),
                        domainCount = obj.optInt("domainCount", 0),
                        lastUpdatedMs = obj.optLong("lastUpdatedMs", 0L),
                        lastError = obj.optString("lastError", "").ifBlank { null },
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun saveCustomSources(sources: List<CustomSource>) {
        val arr = JSONArray()
        for (s in sources) {
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("url", s.url)
                    put("enabled", s.enabled)
                    put("domainCount", s.domainCount)
                    put("lastUpdatedMs", s.lastUpdatedMs)
                    if (s.lastError != null) put("lastError", s.lastError)
                }
            )
        }
        prefs.edit { putString(KEY_CUSTOM_SOURCES, arr.toString()) }
    }

    fun addOrUpdateCustomSource(url: String, domainCount: Int, error: String? = null): CustomSource {
        val existing = getCustomSources().toMutableList()
        val idx = existing.indexOfFirst { it.url.equals(url, ignoreCase = true) }
        val hostLabel = try {
            java.net.URI(url).host?.removePrefix("www.") ?: url
        } catch (_: Exception) {
            url
        }
        val entry = if (idx >= 0) {
            existing[idx].copy(
                domainCount = domainCount,
                lastUpdatedMs = System.currentTimeMillis(),
                lastError = error,
            )
        } else {
            CustomSource(
                id = UUID.randomUUID().toString(),
                name = hostLabel,
                url = url,
                enabled = true,
                domainCount = domainCount,
                lastUpdatedMs = System.currentTimeMillis(),
                lastError = error,
            )
        }
        if (idx >= 0) existing[idx] = entry else existing.add(entry)
        saveCustomSources(existing)
        return entry
    }

    fun setCustomSourceEnabled(sourceId: String, enabled: Boolean) {
        val updated = getCustomSources().map {
            if (it.id == sourceId) it.copy(enabled = enabled) else it
        }
        saveCustomSources(updated)
    }

    fun deleteCustomSource(sourceId: String) {
        val updated = getCustomSources().filterNot { it.id == sourceId }
        saveCustomSources(updated)
        customListFile(sourceId).delete()
    }

    fun syncedCatalogDir(): File {
        migrateLegacyCatalogDir(appCtx.filesDir)
        return File(appCtx.filesDir, CATALOG_DIR_NAME).apply { mkdirs() }
    }

    fun syncedListFile(categoryId: String): File =
        File(syncedCatalogDir(), "domains_${categoryId}.txt")

    fun syncedVendorsFile(): File =
        File(syncedCatalogDir(), "vendors.json")

    fun customListFile(sourceId: String): File =
        File(syncedCatalogDir(), "custom_${sourceId}.txt")

    companion object {
        @Deprecated("Legacy storage dir name — kept only for one-time automatic migration.")
        private const val LEGACY_CATALOG_DIR_NAME = "dns_shield_blocklists"
        private const val CATALOG_DIR_NAME = "dns_shield_catalog"

        private val LEGACY_CURATED_FILE_MAP = mapOf(
            "sentinel_ads.txt" to "domains_ads.txt",
            "sentinel_trackers.txt" to "domains_trackers.txt",
            "sentinel_malware.txt" to "domains_malware.txt",
            "sentinel_vendors.json" to "vendors.json",
        )

        /**
         * Idempotently migrates legacy cached curated lists and custom URL lists from
         * `filesDir/dns_shield_blocklists/` into `filesDir/dns_shield_catalog/` without overwriting
         * newer files, and removes the legacy directory once empty.
         */
        @Suppress("DEPRECATION")
        @Synchronized
        internal fun migrateLegacyCatalogDir(filesDir: File) {
            val legacyDir = File(filesDir, LEGACY_CATALOG_DIR_NAME)
            if (!legacyDir.isDirectory) return
            val targetDir = File(filesDir, CATALOG_DIR_NAME)
            val entries = legacyDir.listFiles() ?: emptyArray()
            for (oldFile in entries) {
                if (!oldFile.isFile) continue
                val newName = LEGACY_CURATED_FILE_MAP[oldFile.name]
                    ?: if (oldFile.name.startsWith("custom_") && oldFile.name.endsWith(".txt")) oldFile.name else null
                if (newName == null) continue
                if (oldFile.length() <= 0L) {
                    oldFile.delete()
                    continue
                }
                targetDir.mkdirs()
                val newFile = File(targetDir, newName)
                if (!newFile.exists() || newFile.length() <= 0L) {
                    if (!oldFile.renameTo(newFile)) {
                        val tmpFile = File(targetDir, ".$newName.tmp")
                        try {
                            oldFile.copyTo(tmpFile, overwrite = true)
                            if (tmpFile.renameTo(newFile)) {
                                oldFile.delete()
                            } else {
                                tmpFile.delete()
                            }
                        } catch (_: Exception) {
                            tmpFile.delete()
                        }
                    }
                } else {
                    oldFile.delete()
                }
            }
            if (legacyDir.listFiles().isNullOrEmpty()) {
                legacyDir.delete()
            }
        }
        const val PREFS_NAME = "sentinel_dns_shield_prefs"
        const val CAT_ADS = "ads"
        const val CAT_TRACKERS = "trackers"
        const val CAT_MALWARE = "malware"
        const val CAT_CUSTOM = "custom"

        const val NOTIFY_MODE_OFF = "off"
        const val NOTIFY_MODE_SILENT = "silent"
        const val NOTIFY_MODE_BANNER = "banner"

        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_CAT_ADS = "cat_ads"
        private const val KEY_CAT_TRACKERS = "cat_trackers"
        private const val KEY_CAT_MALWARE = "cat_malware"
        private const val KEY_AUTO_SYNC = "auto_sync"
        private const val KEY_NOTIFY_MASTER = "notify_master"
        private const val KEY_NOTIFY_MODE = "notify_mode"
        private const val KEY_NOTIFY_SOUND = "notify_sound"
        private const val KEY_LAST_SYNC_MS = "last_sync_ms"
        private const val KEY_BLOCKED_COUNT = "blocked_count"
        private const val KEY_WHITELIST = "whitelist"
        private const val KEY_BLACKLIST = "blacklist"
        private const val KEY_CUSTOM_SOURCES = "custom_sources"
    }
}
