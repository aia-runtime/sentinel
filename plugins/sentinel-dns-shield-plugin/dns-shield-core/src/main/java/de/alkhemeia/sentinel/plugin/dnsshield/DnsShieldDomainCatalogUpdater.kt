package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Opt-in HTTPS updater for curated DNS Shield domain catalogs (SHA-256 verified against GitHub manifest)
 * and user-added custom HTTPS filter lists. Zero background network activity unless explicitly triggered.
 */
object DnsShieldDomainCatalogUpdater {

    private const val RAW_BASE = "https://raw.githubusercontent.com/aia-runtime/sentinel/main/domain_catalog"
    private const val MANIFEST_URL = "$RAW_BASE/manifest.json"
    private const val MAX_BYTES = 10L * 1024L * 1024L
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    data class SyncResult(
        val success: Boolean,
        val updatedCount: Int,
        val message: String,
    )

    fun syncCuratedCatalogs(context: Context): SyncResult {
        val store = DnsShieldStore(context)
        return try {
            val manifestBytes = downloadHttpsBytes("$MANIFEST_URL?t=${System.currentTimeMillis() / 1000L}", 512L * 1024L)
                ?: return SyncResult(false, 0, "Manifest download failed")
            val json = JSONObject(String(manifestBytes, Charsets.UTF_8))
            val listsObj = json.optJSONObject("categories") ?: json.optJSONObject("lists") ?: json
            val categories = listOf(
                DnsShieldStore.CAT_ADS to "ads.txt",
                DnsShieldStore.CAT_TRACKERS to "trackers.txt",
                DnsShieldStore.CAT_MALWARE to "malware.txt",
            )
            var updated = 0
            for ((catId, remoteFile) in categories) {
                val entry = listsObj.optJSONObject(catId) ?: continue
                val expectedSha = entry.optString("sha256", "").trim().lowercase(Locale.US)
                if (expectedSha.length != 64) continue
                val data = downloadHttpsBytes("$RAW_BASE/$remoteFile?t=${System.currentTimeMillis() / 1000L}", MAX_BYTES)
                    ?: continue
                val actualSha = sha256Hex(data)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) continue
                store.syncedListFile(catId).writeBytes(data)
                updated++
            }
            // Optional curated vendor map (vendors.json) with SHA-256 verification
            val vendorsObj = json.optJSONObject("vendors")
            if (vendorsObj != null && vendorsObj.optString("file") == "vendors.json") {
                val expectedVendorSha = vendorsObj.optString("sha256", "").trim().lowercase(Locale.US)
                if (expectedVendorSha.length == 64) {
                    val vData = downloadHttpsBytes("$RAW_BASE/vendors.json?t=${System.currentTimeMillis() / 1000L}", 512L * 1024L)
                    if (vData != null && sha256Hex(vData).equals(expectedVendorSha, ignoreCase = true)) {
                        store.syncedVendorsFile().writeBytes(vData)
                        DnsVendorResolver.getInstance(context).reload()
                    }
                }
            }
            if (updated > 0) {
                store.lastSyncMs = System.currentTimeMillis()
                DnsShieldEngine.getInstance(context).reloadAsync()
                SyncResult(true, updated, "Updated $updated/3 filter lists")
            } else {
                SyncResult(false, 0, "No filter lists could be verified")
            }
        } catch (e: Exception) {
            SyncResult(false, 0, e.message ?: "Sync failed")
        }
    }

    fun addAndFetchCustomUrl(context: Context, rawUrl: String): SyncResult {
        val trimmed = rawUrl.trim()
        if (!isValidCustomHttpsUrl(trimmed)) {
            return SyncResult(false, 0, "Only public https:// URLs are allowed")
        }
        val store = DnsShieldStore(context)
        return try {
            val bytes = downloadHttpsBytes(trimmed, MAX_BYTES)
                ?: return SyncResult(false, 0, "Download failed")
            val normalizedDomains = LinkedHashSet<String>()
            String(bytes, Charsets.UTF_8).lineSequence().forEach { line ->
                DnsShieldDomainCatalogNormalizer.normalizeLine(line)?.let { normalizedDomains.add(it) }
            }
            if (normalizedDomains.isEmpty()) {
                return SyncResult(false, 0, "No valid domains found in list")
            }
            val source = store.addOrUpdateCustomSource(trimmed, normalizedDomains.size)
            store.customListFile(source.id).writeText(normalizedDomains.joinToString("\n"), Charsets.UTF_8)
            DnsShieldEngine.getInstance(context).reloadAsync()
            SyncResult(true, normalizedDomains.size, "Loaded ${normalizedDomains.size} domains")
        } catch (e: Exception) {
            SyncResult(false, 0, e.message ?: "Download error")
        }
    }

    fun isValidCustomHttpsUrl(rawUrl: String): Boolean {
        return try {
            val uri = URI(rawUrl)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            if (host == "localhost" || host.endsWith(".local") || host.startsWith("127.") ||
                host.startsWith("10.") || host.startsWith("192.168.") || host == "::1"
            ) {
                return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun downloadHttpsBytes(urlStr: String, maxBytes: Long): ByteArray? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.instanceFollowRedirects = true
        conn.requestMethod = "GET"
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
