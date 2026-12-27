package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

/**
 * Local daily-bucketed aggregator for allowed and blocked ad/tracker DNS queries.
 *
 * Design invariants:
 * - Zero raw query log bloat: aggregates into compact daily buckets (`YYYY-MM-DD`, max 90 days).
 * - 2-second retry burst damping per `(groupKey, category, wasBlocked)` for realistic value & data savings
 *   while preserving exact raw request counts.
 * - Conservative industry benchmarks:
 *   - Ads: 0.0003 / valued request, ~80 KB saved per valued blocked request
 *   - Trackers: 0.0002 / valued request, ~8 KB saved per valued blocked request
 */
class DnsDataValueStatsStore(
    private val storageFile: File,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {

    data class VendorAggregateRow(
        val groupKey: String,
        val displayName: String,
        val category: String, // "ads", "trackers", or "mixed"
        val rawBlocked: Long,
        val rawAllowed: Long,
        val valuedBlocked: Long,
        val valuedAllowed: Long,
        val blockedValue: Double,
        val allowedValue: Double,
        val savedKb: Long,
        val sampleDomains: List<String>,
    ) {
        val totalValue: Double get() = blockedValue + allowedValue
        val totalRaw: Long get() = rawBlocked + rawAllowed
    }

    data class SummarySnapshot(
        val totalBlockedValue: Double,
        val totalAllowedValue: Double,
        val totalRawBlocked: Long,
        val totalRawAllowed: Long,
        val totalSavedKb: Long,
        val rows: List<VendorAggregateRow>,
        val observedDays: Int = 0,
    )

    private data class BucketEntry(
        val groupKey: String,
        var displayName: String,
        val category: String, // "ads" or "trackers"
        var rawBlocked: Long = 0L,
        var rawAllowed: Long = 0L,
        var valuedBlocked: Long = 0L,
        var valuedAllowed: Long = 0L,
        val sampleDomains: LinkedHashSet<String> = LinkedHashSet(),
    )

    // dayKey (YYYY-MM-DD) -> ("groupKey|category" -> BucketEntry)
    private val buckets = LinkedHashMap<String, MutableMap<String, BucketEntry>>()
    private val burstLastSeenMs = ConcurrentHashMap<String, Long>()

    @Volatile
    private var loaded = false

    @Volatile
    private var lastFlushMs = 0L

    @Volatile
    private var dirty = false

    fun recordObservation(
        resolved: DnsVendorResolver.ResolvedVendor,
        category: String,
        wasBlocked: Boolean,
    ) {
        val cat = normalizeCategory(category) ?: return
        ensureLoaded()
        val now = clockMs()
        val dayKey = formatDayKey(now)
        val entryKey = "${resolved.groupKey}|$cat"
        val burstKey = "$entryKey|${if (wasBlocked) "1" else "0"}"

        val prevBurst = burstLastSeenMs[burstKey]
        val countsForValue = prevBurst == null || (now - prevBurst) >= BURST_DAMPING_WINDOW_MS
        if (countsForValue) {
            burstLastSeenMs[burstKey] = now
        }

        synchronized(buckets) {
            val dayMap = buckets.getOrPut(dayKey) { LinkedHashMap() }
            val entry = dayMap.getOrPut(entryKey) {
                BucketEntry(
                    groupKey = resolved.groupKey,
                    displayName = resolved.displayName,
                    category = cat,
                )
            }
            entry.displayName = resolved.displayName
            if (wasBlocked) {
                entry.rawBlocked++
                if (countsForValue) entry.valuedBlocked++
            } else {
                entry.rawAllowed++
                if (countsForValue) entry.valuedAllowed++
            }
            if (resolved.rootDomain.isNotEmpty() && entry.sampleDomains.size < MAX_SAMPLE_DOMAINS) {
                entry.sampleDomains.add(resolved.rootDomain)
            }
            dirty = true
            if (now - lastFlushMs >= FLUSH_INTERVAL_MS) {
                pruneOldDaysLocked(now)
                persistLocked()
                lastFlushMs = now
                dirty = false
            }
        }
    }

    fun flushNow() {
        ensureLoaded()
        synchronized(buckets) {
            if (!dirty) return
            val now = clockMs()
            pruneOldDaysLocked(now)
            persistLocked()
            lastFlushMs = now
            dirty = false
        }
    }

    /**
     * Exports all daily Data Value buckets in schema v1 JSON format so host state can be
     * transferred losslessly when upgrading from embedded DNS Shield to the standalone APK.
     */
    fun exportSnapshotJson(): String {
        ensureLoaded()
        synchronized(buckets) {
            val daysObj = JSONObject()
            for ((dayKey, dayMap) in buckets) {
                val arr = JSONArray()
                for (entry in dayMap.values) {
                    arr.put(
                        JSONObject().apply {
                            put("g", entry.groupKey)
                            put("n", entry.displayName)
                            put("c", entry.category)
                            put("rb", entry.rawBlocked)
                            put("ra", entry.rawAllowed)
                            put("vb", entry.valuedBlocked)
                            put("va", entry.valuedAllowed)
                            if (entry.sampleDomains.isNotEmpty()) {
                                put("d", JSONArray(entry.sampleDomains.toList()))
                            }
                        }
                    )
                }
                daysObj.put(dayKey, arr)
            }
            return JSONObject().apply {
                put("schema_version", 1)
                put("days", daysObj)
            }.toString()
        }
    }

    /**
     * Idempotently merges a schema v1 JSON snapshot exported by [exportSnapshotJson] into this store.
     * Uses per-entry maximum values so repeated migrations never double-count existing observations.
     *
     * @return `true` if at least one bucket entry was added or updated.
     */
    fun mergeFromSnapshotJson(rawJson: String): Boolean {
        if (rawJson.isBlank()) return false
        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return false
        }
        val daysObj = root.optJSONObject("days") ?: return false
        ensureLoaded()
        var changed = false
        synchronized(buckets) {
            val dayKeys = daysObj.keys()
            while (dayKeys.hasNext()) {
                val dayKey = dayKeys.next()
                val arr = daysObj.optJSONArray(dayKey) ?: continue
                val dayMap = buckets.getOrPut(dayKey) { LinkedHashMap() }
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val gKey = obj.optString("g", "").ifBlank { continue }
                    val cat = normalizeCategory(obj.optString("c", "")) ?: continue
                    val displayName = obj.optString("n", gKey).ifBlank { gKey }
                    val rb = obj.optLong("rb", 0L).coerceAtLeast(0L)
                    val ra = obj.optLong("ra", 0L).coerceAtLeast(0L)
                    val vb = obj.optLong("vb", 0L).coerceAtLeast(0L)
                    val va = obj.optLong("va", 0L).coerceAtLeast(0L)
                    val key = "$gKey|$cat"
                    val existing = dayMap[key]
                    if (existing == null) {
                        val created = BucketEntry(
                            groupKey = gKey,
                            displayName = displayName,
                            category = cat,
                            rawBlocked = rb,
                            rawAllowed = ra,
                            valuedBlocked = vb,
                            valuedAllowed = va,
                        )
                        val doms = obj.optJSONArray("d")
                        if (doms != null) {
                            for (j in 0 until doms.length()) {
                                val d = doms.optString(j, "").trim()
                                if (d.isNotEmpty() && created.sampleDomains.size < MAX_SAMPLE_DOMAINS) {
                                    created.sampleDomains.add(d)
                                }
                            }
                        }
                        dayMap[key] = created
                        changed = true
                    } else {
                        if (rb > existing.rawBlocked) { existing.rawBlocked = rb; changed = true }
                        if (ra > existing.rawAllowed) { existing.rawAllowed = ra; changed = true }
                        if (vb > existing.valuedBlocked) { existing.valuedBlocked = vb; changed = true }
                        if (va > existing.valuedAllowed) { existing.valuedAllowed = va; changed = true }
                        val doms = obj.optJSONArray("d")
                        if (doms != null) {
                            for (j in 0 until doms.length()) {
                                val d = doms.optString(j, "").trim()
                                if (d.isNotEmpty() && existing.sampleDomains.size < MAX_SAMPLE_DOMAINS && existing.sampleDomains.add(d)) {
                                    changed = true
                                }
                            }
                        }
                    }
                }
            }
            if (changed) {
                val now = clockMs()
                pruneOldDaysLocked(now)
                persistLocked()
                lastFlushMs = now
                dirty = false
            }
        }
        return changed
    }

    fun querySummary(
        period: String = PERIOD_ALL,
        categoryFilter: String = FILTER_ALL,
        maxRows: Int = 40,
    ): SummarySnapshot {
        ensureLoaded()
        val now = clockMs()
        val customRange = parseCustomRange(period)
        val cutoffDayKey = if (customRange != null) customRange.first else cutoffDayKeyForPeriod(period, now)
        val endDayKey = customRange?.second

        val merged = LinkedHashMap<String, MutableAggregate>()
        var totalBlockedVal = 0.0
        var totalAllowedVal = 0.0
        var totalRawBlocked = 0L
        var totalRawAllowed = 0L
        var totalSavedKb = 0L
        var observedDays = 0

        synchronized(buckets) {
            for ((dayKey, dayMap) in buckets) {
                if (cutoffDayKey != null && dayKey < cutoffDayKey) continue
                if (endDayKey != null && dayKey > endDayKey) continue
                var matchedInDay = false
                for (entry in dayMap.values) {
                    if (categoryFilter == FILTER_ADS && entry.category != DnsShieldStore.CAT_ADS) continue
                    if (categoryFilter == FILTER_TRACKERS && entry.category != DnsShieldStore.CAT_TRACKERS) continue
                    matchedInDay = true

                    val unitValue = unitValueFor(entry.category)
                    val unitKb = savedKbFor(entry.category)
                    val bVal = entry.valuedBlocked * unitValue
                    val aVal = entry.valuedAllowed * unitValue
                    val kb = entry.valuedBlocked * unitKb

                    totalBlockedVal += bVal
                    totalAllowedVal += aVal
                    totalRawBlocked += entry.rawBlocked
                    totalRawAllowed += entry.rawAllowed
                    totalSavedKb += kb

                    val agg = merged.getOrPut(entry.groupKey) {
                        MutableAggregate(
                            groupKey = entry.groupKey,
                            displayName = entry.displayName,
                        )
                    }
                    agg.displayName = entry.displayName
                    agg.categories.add(entry.category)
                    agg.rawBlocked += entry.rawBlocked
                    agg.rawAllowed += entry.rawAllowed
                    agg.valuedBlocked += entry.valuedBlocked
                    agg.valuedAllowed += entry.valuedAllowed
                    agg.blockedValue += bVal
                    agg.allowedValue += aVal
                    agg.savedKb += kb
                    for (dom in entry.sampleDomains) {
                        if (agg.sampleDomains.size < MAX_SAMPLE_DOMAINS) {
                            agg.sampleDomains.add(dom)
                        }
                    }
                }
                if (matchedInDay) observedDays++
            }
        }

        val sortedRows = merged.values
            .map { agg ->
                val catLabel = when {
                    agg.categories.size > 1 -> "mixed"
                    agg.categories.isNotEmpty() -> agg.categories.first()
                    else -> DnsShieldStore.CAT_TRACKERS
                }
                VendorAggregateRow(
                    groupKey = agg.groupKey,
                    displayName = agg.displayName,
                    category = catLabel,
                    rawBlocked = agg.rawBlocked,
                    rawAllowed = agg.rawAllowed,
                    valuedBlocked = agg.valuedBlocked,
                    valuedAllowed = agg.valuedAllowed,
                    blockedValue = agg.blockedValue,
                    allowedValue = agg.allowedValue,
                    savedKb = agg.savedKb,
                    sampleDomains = agg.sampleDomains.toList(),
                )
            }
            .sortedWith(compareByDescending<VendorAggregateRow> { it.totalValue }.thenByDescending { it.totalRaw })
            .take(maxRows)

        return SummarySnapshot(
            totalBlockedValue = totalBlockedVal,
            totalAllowedValue = totalAllowedVal,
            totalRawBlocked = totalRawBlocked,
            totalRawAllowed = totalRawAllowed,
            totalSavedKb = totalSavedKb,
            rows = sortedRows,
            observedDays = observedDays,
        )
    }

    fun resetAll() {
        ensureLoaded()
        burstLastSeenMs.clear()
        synchronized(buckets) {
            buckets.clear()
            dirty = false
            lastFlushMs = clockMs()
            try {
                if (storageFile.exists()) storageFile.delete()
            } catch (_: Exception) {}
        }
    }

    private class MutableAggregate(
        val groupKey: String,
        var displayName: String,
        val categories: LinkedHashSet<String> = LinkedHashSet(),
        var rawBlocked: Long = 0L,
        var rawAllowed: Long = 0L,
        var valuedBlocked: Long = 0L,
        var valuedAllowed: Long = 0L,
        var blockedValue: Double = 0.0,
        var allowedValue: Double = 0.0,
        var savedKb: Long = 0L,
        val sampleDomains: LinkedHashSet<String> = LinkedHashSet(),
    )

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(buckets) {
            if (loaded) return
            if (storageFile.isFile && storageFile.length() > 0L) {
                try {
                    val root = JSONObject(storageFile.readText(Charsets.UTF_8))
                    val daysObj = root.optJSONObject("days")
                    if (daysObj != null) {
                        val dayKeys = daysObj.keys()
                        while (dayKeys.hasNext()) {
                            val dayKey = dayKeys.next()
                            val arr = daysObj.optJSONArray(dayKey) ?: continue
                            val dayMap = LinkedHashMap<String, BucketEntry>()
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val gKey = obj.optString("g", "").ifBlank { continue }
                                val cat = normalizeCategory(obj.optString("c", "")) ?: continue
                                val entry = BucketEntry(
                                    groupKey = gKey,
                                    displayName = obj.optString("n", gKey),
                                    category = cat,
                                    rawBlocked = obj.optLong("rb", 0L),
                                    rawAllowed = obj.optLong("ra", 0L),
                                    valuedBlocked = obj.optLong("vb", 0L),
                                    valuedAllowed = obj.optLong("va", 0L),
                                )
                                val doms = obj.optJSONArray("d")
                                if (doms != null) {
                                    for (j in 0 until doms.length()) {
                                        val d = doms.optString(j, "").trim()
                                        if (d.isNotEmpty()) entry.sampleDomains.add(d)
                                    }
                                }
                                dayMap["$gKey|$cat"] = entry
                            }
                            if (dayMap.isNotEmpty()) buckets[dayKey] = dayMap
                        }
                    }
                } catch (_: Exception) {}
            }
            loaded = true
        }
    }

    private fun pruneOldDaysLocked(nowMs: Long) {
        val cutoff = cutoffDayKeyDaysBack(RETENTION_DAYS, nowMs)
        val iter = buckets.keys.iterator()
        while (iter.hasNext()) {
            if (iter.next() < cutoff) iter.remove()
        }
    }

    private fun persistLocked() {
        try {
            storageFile.parentFile?.mkdirs()
            val daysObj = JSONObject()
            for ((dayKey, dayMap) in buckets) {
                val arr = JSONArray()
                for (entry in dayMap.values) {
                    arr.put(
                        JSONObject().apply {
                            put("g", entry.groupKey)
                            put("n", entry.displayName)
                            put("c", entry.category)
                            put("rb", entry.rawBlocked)
                            put("ra", entry.rawAllowed)
                            put("vb", entry.valuedBlocked)
                            put("va", entry.valuedAllowed)
                            if (entry.sampleDomains.isNotEmpty()) {
                                put("d", JSONArray(entry.sampleDomains.toList()))
                            }
                        }
                    )
                }
                daysObj.put(dayKey, arr)
            }
            val root = JSONObject().apply {
                put("schema_version", 1)
                put("days", daysObj)
            }
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {}
    }

    companion object {
        const val ESTIMATED_VALUE_PER_AD = 0.0003
        const val ESTIMATED_VALUE_PER_TRACKER = 0.0002
        const val ESTIMATED_KB_PER_BLOCKED_AD = 80L
        const val ESTIMATED_KB_PER_BLOCKED_TRACKER = 8L

        const val BURST_DAMPING_WINDOW_MS = 2_000L
        const val FLUSH_INTERVAL_MS = 5_000L
        const val RETENTION_DAYS = 90
        private const val MAX_SAMPLE_DOMAINS = 5

        const val PERIOD_TODAY = "today"
        const val PERIOD_7D = "7d"
        const val PERIOD_30D = "30d"
        const val PERIOD_ALL = "all"

        const val FILTER_ALL = "all"
        const val FILTER_TRACKERS = "trackers"
        const val FILTER_ADS = "ads"

        @Volatile
        private var instance: DnsDataValueStatsStore? = null

        fun getInstance(context: Context): DnsDataValueStatsStore =
            instance ?: synchronized(this) {
                instance ?: DnsDataValueStatsStore(
                    storageFile = File((context.applicationContext ?: context).filesDir, "dns_shield_data_value_stats.json")
                ).also { instance = it }
            }

        fun normalizeCategory(raw: String?): String? = when (raw?.trim()?.lowercase(Locale.US)) {
            DnsShieldStore.CAT_ADS, "ad" -> DnsShieldStore.CAT_ADS
            DnsShieldStore.CAT_TRACKERS, "tracker" -> DnsShieldStore.CAT_TRACKERS
            else -> null
        }

        fun unitValueFor(category: String): Double = when (category) {
            DnsShieldStore.CAT_ADS -> ESTIMATED_VALUE_PER_AD
            DnsShieldStore.CAT_TRACKERS -> ESTIMATED_VALUE_PER_TRACKER
            else -> 0.0
        }

        fun savedKbFor(category: String): Long = when (category) {
            DnsShieldStore.CAT_ADS -> ESTIMATED_KB_PER_BLOCKED_AD
            DnsShieldStore.CAT_TRACKERS -> ESTIMATED_KB_PER_BLOCKED_TRACKER
            else -> 0L
        }

        /** Formats estimated currency automatically by app language (`$` for EN, `€` for DE/FR/ES). */
        fun formatCurrency(amount: Double, locale: Locale = Locale.getDefault()): String {
            val lang = locale.language.lowercase(Locale.US)
            val rounded = if (amount < 0.0) 0.0 else amount
            return if (lang == "en") {
                String.format(Locale.US, "$%.2f", rounded)
            } else {
                String.format(locale, "%.2f €", rounded)
            }
        }

        /** Formats saved data volume cleanly in KB, MB, or GB. */
        fun formatDataVolume(totalKb: Long, locale: Locale = Locale.getDefault()): String {
            val kb = totalKb.coerceAtLeast(0L)
            return when {
                kb >= 1_048_576L -> String.format(locale, "%.2f GB", kb / 1_048_576.0)
                kb >= 1_024L -> String.format(locale, "%.1f MB", kb / 1_024.0)
                else -> "$kb KB"
            }
        }

        internal fun formatDayKey(epochMs: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(epochMs))
        }

        private val CUSTOM_RANGE_REGEX = Regex("^range:(\\d{4}-\\d{2}-\\d{2}):(\\d{4}-\\d{2}-\\d{2})$")

        /** Parses `range:YYYY-MM-DD:YYYY-MM-DD` into `(startDayKey, endDayKey)` ordered ascending. */
        fun parseCustomRange(period: String): Pair<String, String>? {
            val m = CUSTOM_RANGE_REGEX.matchEntire(period.trim()) ?: return null
            val a = m.groupValues[1]
            val b = m.groupValues[2]
            return if (a <= b) a to b else b to a
        }

        private fun cutoffDayKeyForPeriod(period: String, nowMs: Long): String? = when (period) {
            PERIOD_TODAY -> formatDayKey(nowMs)
            PERIOD_7D -> cutoffDayKeyDaysBack(6, nowMs)
            PERIOD_30D -> cutoffDayKeyDaysBack(29, nowMs)
            else -> null
        }

        private fun cutoffDayKeyDaysBack(daysBack: Int, nowMs: Long): String {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.timeInMillis = nowMs
            cal.add(Calendar.DAY_OF_YEAR, -daysBack)
            return formatDayKey(cal.timeInMillis)
        }
    }
}
