package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import de.alkhemeia.sentinel.plugin.dnsshield.core.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Builds Sentinel's frameless Material 3 JSON UI layout (4 tabs: Overview, Data Value, Filter Lists, Exceptions)
 * using Sentinel's canonical `components -> [{ type: "tabs", tabs: [...] }]` schema.
 */
object DnsShieldUiBuilder {

    const val ACTION_TOGGLE_MASTER = "dns_shield_toggle_master"
    const val ACTION_TOGGLE_CATEGORY = "dns_shield_toggle_category"
    const val ACTION_SYNC_CATALOGS = "dns_shield_sync_catalogs"
    @Deprecated("Legacy action ID — kept as fallback for older hosts.")
    const val LEGACY_ACTION_SYNC_BLOCKLISTS = "dns_shield_sync_blocklists"
    const val ACTION_ADD_CUSTOM_URL = "dns_shield_add_custom_url"
    const val ACTION_TOGGLE_CUSTOM_PREFIX = "dns_shield_toggle_custom_"
    const val ACTION_DELETE_CUSTOM_PREFIX = "dns_shield_delete_custom_"
    const val ACTION_ADD_WHITELIST = "dns_shield_add_whitelist"
    const val ACTION_REMOVE_WHITELIST_PREFIX = "dns_shield_remove_whitelist_"
    const val ACTION_ADD_BLACKLIST = "dns_shield_add_blacklist"
    const val ACTION_REMOVE_BLACKLIST_PREFIX = "dns_shield_remove_blacklist_"
    const val ACTION_RESET_EXCEPTIONS = "dns_shield_reset_exceptions"
    const val ACTION_DV_SELECT_CATEGORY = "dns_shield_dv_category"
    const val ACTION_DV_SELECT_PERIOD = "dns_shield_dv_period"
    const val ACTION_DV_RESET = "dns_shield_dv_reset"
    const val ACTION_MIGRATE_HOST_STATE = "__sentinel_migrate_state__"

    @Volatile
    private var selectedDvCategory: String = DnsDataValueStatsStore.FILTER_ALL

    @Volatile
    private var selectedDvPeriod: String = DnsDataValueStatsStore.PERIOD_ALL

    fun buildLayoutJson(
        context: Context,
        toastMessage: String? = null,
        allowAdTrackerBlocking: Boolean = false,
    ): String {
        val store = DnsShieldStore(context)
        val engine = DnsShieldEngine.getInstance(context, allowAdTrackerBlocking = allowAdTrackerBlocking)
        val isActive = store.isMasterEnabled
        val totalRules = engine.getTotalRuleCount()
        val blockedCount = store.blockedCount
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()

        val overviewComponents = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "protection_header")
                put("icon", "block")
                put("title", context.getString(R.string.dns_shield_title))
                put("subtitle", context.getString(R.string.dns_shield_subtitle))
                put("badge_text", context.getString(if (isActive) R.string.dns_shield_status_active else R.string.dns_shield_status_paused))
                put("badge_style", if (isActive) "active" else "error")
                put("detail_rows", JSONArray().apply {
                    put(JSONObject().put("label", context.getString(R.string.dns_shield_metric_rules)).put("value", totalRules.toString()))
                    put(JSONObject().put("label", context.getString(R.string.dns_shield_metric_blocked)).put("value", blockedCount.toString()))
                })
            })
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_master_switch))
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "switch")
                        put("id", ACTION_TOGGLE_MASTER)
                        put("action_id", ACTION_TOGGLE_MASTER)
                        put("title", context.getString(R.string.dns_shield_master_switch))
                        put("subtitle", context.getString(R.string.dns_shield_master_switch_desc))
                        put("checked", isActive)
                    })
                })
            })
        }

        val dataValueComponents = buildDataValueComponents(context, locale)

        val lastSyncText = if (store.lastSyncMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(store.lastSyncMs))
        } else {
            context.getString(R.string.dns_shield_never_synced)
        }

        val listsComponents = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_categories_header))
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "toggle_chip_grid")
                        put("id", ACTION_TOGGLE_CATEGORY)
                        put("action_id", ACTION_TOGGLE_CATEGORY)
                        put("columns", 2)
                        put("items", JSONArray().apply {
                            if (allowAdTrackerBlocking) {
                                put(chipItem(DnsShieldStore.CAT_ADS, context.getString(R.string.dns_shield_cat_ads), store.isAdsEnabled, isActive))
                                put(chipItem(DnsShieldStore.CAT_TRACKERS, context.getString(R.string.dns_shield_cat_trackers), store.isTrackersEnabled, isActive))
                            }
                            put(chipItem(DnsShieldStore.CAT_MALWARE, context.getString(R.string.dns_shield_cat_malware), store.isMalwareEnabled, isActive))
                        })
                    })
                })
            })
            if (allowAdTrackerBlocking) {
                put(JSONObject().apply {
                    put("type", "category_group")
                    put("title", context.getString(R.string.dns_shield_curated_lists_header))
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "row")
                            put("icon", "sync")
                            put("title", context.getString(R.string.dns_shield_last_sync))
                            put("subtitle", lastSyncText)
                            put("enabled", false)
                        })
                        put(JSONObject().apply {
                            put("type", "button")
                            put("id", ACTION_SYNC_CATALOGS)
                            put("action_id", ACTION_SYNC_CATALOGS)
                            put("icon", "refresh")
                            put("label", context.getString(R.string.dns_shield_sync_now))
                        })
                    })
                })
                put(JSONObject().apply {
                    put("type", "category_group")
                    put("title", context.getString(R.string.dns_shield_custom_lists_header))
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text_input_action")
                            put("id", ACTION_ADD_CUSTOM_URL)
                            put("action_id", ACTION_ADD_CUSTOM_URL)
                            put("placeholder", "https://example.org/hosts.txt")
                            put("action_label", context.getString(R.string.dns_shield_add))
                        })
                        for (src in store.getCustomSources()) {
                            put(JSONObject().apply {
                                put("type", "switch")
                                put("id", "$ACTION_TOGGLE_CUSTOM_PREFIX${src.id}")
                                put("action_id", "$ACTION_TOGGLE_CUSTOM_PREFIX${src.id}")
                                put("title", src.name)
                                put("subtitle", "${src.domainCount} domains · ${src.url}")
                                put("checked", src.enabled)
                            })
                            put(JSONObject().apply {
                                val removeLabel = "${context.getString(R.string.dns_shield_remove)}: ${src.name}"
                                put("type", "button")
                                put("id", "$ACTION_DELETE_CUSTOM_PREFIX${src.id}")
                                put("action_id", "$ACTION_DELETE_CUSTOM_PREFIX${src.id}")
                                put("icon", "delete")
                                put("label", removeLabel)
                                put("style", "destructive")
                                put("host_action", JSONObject().apply {
                                    put("type", "dialog_confirm")
                                    put("dialog_title", removeLabel)
                                    put("dialog_message", context.getString(R.string.dns_shield_delete_custom_confirm_fmt, src.name))
                                    put("confirm_text", context.getString(R.string.dns_shield_remove))
                                    put("cancel_text", context.getString(R.string.dns_shield_cancel))
                                    put("is_destructive", true)
                                })
                            })
                        }
                    })
                })
            }
        }

        val totalExceptions = store.getWhitelistedDomains().size +
            if (allowAdTrackerBlocking) store.getBlacklistedDomains().size else 0
        val exceptionsComponents = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "protection_header")
                put("icon", "tune")
                put("title", context.getString(R.string.dns_shield_tab_exceptions))
                put("subtitle", context.getString(R.string.dns_shield_whitelist_header))
                put("badge_text", totalExceptions.toString())
                put("badge_style", if (totalExceptions > 0) "active" else "neutral")
            })
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_whitelist_header))
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text_input_action")
                        put("id", ACTION_ADD_WHITELIST)
                        put("action_id", ACTION_ADD_WHITELIST)
                        put("placeholder", "example.com")
                        put("action_label", context.getString(R.string.dns_shield_allow))
                    })
                    for (dom in store.getWhitelistedDomains().sorted()) {
                        put(JSONObject().apply {
                            put("type", "row")
                            put("icon", "check_circle")
                            put("title", dom)
                            put("subtitle", context.getString(R.string.dns_shield_remove))
                            put("action_id", "$ACTION_REMOVE_WHITELIST_PREFIX$dom")
                        })
                    }
                })
            })
            if (allowAdTrackerBlocking) {
                put(JSONObject().apply {
                    put("type", "category_group")
                    put("title", context.getString(R.string.dns_shield_blacklist_header))
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text_input_action")
                            put("id", ACTION_ADD_BLACKLIST)
                            put("action_id", ACTION_ADD_BLACKLIST)
                            put("placeholder", "tracker.example.com")
                            put("action_label", context.getString(R.string.dns_shield_block))
                        })
                        for (dom in store.getBlacklistedDomains().sorted()) {
                            put(JSONObject().apply {
                                put("type", "row")
                                put("icon", "block")
                                put("title", dom)
                                put("subtitle", context.getString(R.string.dns_shield_remove))
                                put("action_id", "$ACTION_REMOVE_BLACKLIST_PREFIX$dom")
                            })
                        }
                    })
                })
            }
            if (totalExceptions > 0) {
                put(JSONObject().apply {
                    val resetLabel = context.getString(R.string.dns_shield_reset_exceptions)
                    put("type", "button")
                    put("id", ACTION_RESET_EXCEPTIONS)
                    put("action_id", ACTION_RESET_EXCEPTIONS)
                    put("icon", "delete")
                    put("label", resetLabel)
                    put("style", "destructive")
                    put("host_action", JSONObject().apply {
                        put("type", "dialog_confirm")
                        put("dialog_title", resetLabel)
                        put("dialog_message", context.getString(R.string.dns_shield_reset_exceptions_confirm))
                        put("confirm_text", resetLabel)
                        put("cancel_text", context.getString(R.string.dns_shield_cancel))
                        put("is_destructive", true)
                    })
                })
            }
        }

        return JSONObject().apply {
            put("components", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "tabs")
                    put("id", "dns_shield_main_tabs")
                    put("selected_index", 0)
                    put("tabs", JSONArray().apply {
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_tab_overview))
                            put("icon", "shield")
                            put("components", overviewComponents)
                        })
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_tab_data_value))
                            put("icon", "analytics")
                            put("components", dataValueComponents)
                        })
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_tab_lists))
                            put("icon", "filter_alt")
                            put("components", listsComponents)
                        })
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_tab_exceptions))
                            put("icon", "tune")
                            put("components", exceptionsComponents)
                        })
                    })
                })
            })
            if (!toastMessage.isNullOrBlank()) {
                put("toast_message", toastMessage)
                put("toast_long", true)
            }
        }.toString()
    }

    private fun buildDataValueComponents(context: Context, locale: Locale): JSONArray {
        val snap = DnsDataValueStatsStore.getInstance(context)
            .querySummary(period = selectedDvPeriod, categoryFilter = selectedDvCategory, maxRows = 40)

        val protectedCurrency = DnsDataValueStatsStore.formatCurrency(snap.totalBlockedValue, locale)
        val exposedCurrency = DnsDataValueStatsStore.formatCurrency(snap.totalAllowedValue, locale)
        val savedStr = DnsDataValueStatsStore.formatDataVolume(snap.totalSavedKb, locale)

        val totalRequests = snap.totalRawBlocked + snap.totalRawAllowed
        val protectionRate = if (totalRequests > 0L) {
            ((snap.totalRawBlocked * 100.0) / totalRequests).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
        val badgeText = if (protectionRate == null) {
            context.getString(R.string.dns_shield_dv_badge_ready)
        } else {
            context.getString(R.string.dns_shield_dv_badge_protected_fmt, protectionRate)
        }
        val badgeStyle = when {
            protectionRate == null -> "neutral"
            protectionRate >= 70 -> "active"
            protectionRate >= 30 -> "warning"
            else -> "error"
        }

        val annualized = computeAnnualizedBlockedValue(
            totalBlockedValue = snap.totalBlockedValue,
            totalRawRequests = totalRequests,
            selectedPeriod = selectedDvPeriod,
            observedDays = snap.observedDays,
        )

        val detailRows = JSONArray().apply {
            put(
                JSONObject()
                    .put("label", context.getString(R.string.dns_shield_dv_protected_simple))
                    .put("label_advanced", context.getString(R.string.dns_shield_dv_protected))
                    .put("value", protectedCurrency)
                    .put("value_advanced", "$protectedCurrency (${snap.totalRawBlocked})"),
            )
            put(
                JSONObject()
                    .put("label", context.getString(R.string.dns_shield_dv_exposed_simple))
                    .put("label_advanced", context.getString(R.string.dns_shield_dv_exposed))
                    .put("value", exposedCurrency)
                    .put("value_advanced", "$exposedCurrency (${snap.totalRawAllowed})"),
            )
            put(
                JSONObject()
                    .put("label", context.getString(R.string.dns_shield_dv_saved_simple))
                    .put("label_advanced", context.getString(R.string.dns_shield_dv_saved))
                    .put("value", savedStr),
            )
            if (annualized != null) {
                put(
                    JSONObject()
                        .put("label", context.getString(R.string.dns_shield_dv_projection))
                        .put("value", "~${DnsDataValueStatsStore.formatCurrency(annualized, locale)}"),
                )
            }
        }

        val vendorItems = JSONArray()
        if (snap.rows.isEmpty()) {
            vendorItems.put(
                JSONObject()
                    .put("type", "empty_state")
                    .put("description", context.getString(R.string.dns_shield_dv_empty_simple))
                    .put("description_advanced", context.getString(R.string.dns_shield_dv_empty)),
            )
        } else {
            val grandTotalVal = (snap.totalBlockedValue + snap.totalAllowedValue).coerceAtLeast(0.0)
            for (row in snap.rows) {
                val share = if (grandTotalVal > 0.0) (row.totalValue / grandTotalVal).coerceIn(0.0, 1.0) else 0.0
                val valStr = DnsDataValueStatsStore.formatCurrency(row.totalValue, locale)
                val rowSavedStr = DnsDataValueStatsStore.formatDataVolume(row.savedKb, locale)
                vendorItems.put(JSONObject().apply {
                    put("type", "metric_pie_row")
                    put("title", row.displayName)
                    put("subtitle", context.getString(R.string.dns_shield_dv_row_meta_fmt, row.rawBlocked, row.rawAllowed, rowSavedStr))
                    put("value", "~$valStr")
                    put("share", share)
                    put("accent", if (row.category == DnsShieldStore.CAT_ADS) "ads" else "primary")
                })
            }
        }

        return JSONArray().apply {
            put(JSONObject().apply {
                put("type", "protection_header")
                put("icon", "analytics")
                put("title", context.getString(R.string.dns_shield_dv_title))
                put("description", context.getString(R.string.dns_shield_dv_description))
                put("badge_text", badgeText)
                put("badge_style", badgeStyle)
                put("detail_rows", detailRows)
            })
            val isCustomRange = selectedDvPeriod.startsWith("range:")
            val customParts = if (isCustomRange) selectedDvPeriod.removePrefix("range:").split(":") else null
            val customLabel = context.getString(R.string.dns_shield_dv_period_custom)
            val customDisplay = if (customParts != null && customParts.size == 2) {
                val s = customParts[0].split("-")
                val e = customParts[1].split("-")
                if (s.size == 3 && e.size == 3) "${s[2]}.${s[1]}. – ${e[2]}.${e[1]}." else ""
            } else {
                ""
            }
            put(JSONObject().apply {
                put("type", "dropdown_row")
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", ACTION_DV_SELECT_CATEGORY)
                        put("action_id", ACTION_DV_SELECT_CATEGORY)
                        put("icon", "filter_alt")
                        put("items", JSONArray().apply {
                            put(chipItem(DnsDataValueStatsStore.FILTER_ALL, context.getString(R.string.dns_shield_dv_all), selectedDvCategory == DnsDataValueStatsStore.FILTER_ALL, true))
                            put(chipItem(DnsDataValueStatsStore.FILTER_TRACKERS, context.getString(R.string.dns_shield_cat_trackers), selectedDvCategory == DnsDataValueStatsStore.FILTER_TRACKERS, true))
                            put(chipItem(DnsDataValueStatsStore.FILTER_ADS, context.getString(R.string.dns_shield_cat_ads), selectedDvCategory == DnsDataValueStatsStore.FILTER_ADS, true))
                        })
                    })
                    put(JSONObject().apply {
                        put("id", ACTION_DV_SELECT_PERIOD)
                        put("action_id", ACTION_DV_SELECT_PERIOD)
                        put("icon", "date_range")
                        if (customDisplay.isNotBlank()) put("selected_label", customDisplay)
                        put("items", JSONArray().apply {
                            put(chipItem(DnsDataValueStatsStore.PERIOD_TODAY, context.getString(R.string.dns_shield_dv_today), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_TODAY, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_7D, context.getString(R.string.dns_shield_dv_7d), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_7D, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_30D, context.getString(R.string.dns_shield_dv_30d), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_30D, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_ALL, context.getString(R.string.dns_shield_dv_all), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_ALL, true))
                            put(JSONObject().apply {
                                put("id", "custom_range")
                                put("label", customLabel)
                                put("icon", "date_range")
                                put("selected", isCustomRange)
                                put("host_action", JSONObject().apply {
                                    put("type", "dialog_date_range")
                                    put("dialog_title", customLabel)
                                    if (customParts != null && customParts.size == 2) {
                                        put("initial_start", customParts[0])
                                        put("initial_end", customParts[1])
                                    }
                                })
                            })
                        })
                    })
                })
            })
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_dv_vendors))
                put("items", vendorItems)
            })
            put(
                JSONObject()
                    .put("type", "caption")
                    .put("text", context.getString(R.string.dns_shield_dv_disclaimer_simple))
                    .put("text_advanced", context.getString(R.string.dns_shield_dv_disclaimer)),
            )
            if (snap.totalRawBlocked > 0L || snap.totalRawAllowed > 0L) {
                put(JSONObject().apply {
                    val resetLabel = context.getString(R.string.dns_shield_dv_reset)
                    put("type", "button")
                    put("id", ACTION_DV_RESET)
                    put("action_id", ACTION_DV_RESET)
                    put("icon", "delete")
                    put("label", resetLabel)
                    put("style", "destructive")
                    put("host_action", JSONObject().apply {
                        put("type", "dialog_confirm")
                        put("dialog_title", resetLabel)
                        put("dialog_message", context.getString(R.string.dns_shield_dv_reset_confirm))
                        put("confirm_text", resetLabel)
                        put("cancel_text", context.getString(R.string.dns_shield_cancel))
                        put("is_destructive", true)
                    })
                })
            }
        }
    }

    private fun chipItem(id: String, label: String, selected: Boolean, enabled: Boolean): JSONObject =
        JSONObject().apply {
            put("id", id)
            put("label", label)
            put("selected", selected)
            put("enabled", enabled)
        }

    private const val MIN_REQUESTS_FOR_PROJECTION = 50L
    private const val MILLIS_PER_DAY = 86_400_000L

    internal fun computeAnnualizedBlockedValue(
        totalBlockedValue: Double,
        totalRawRequests: Long,
        selectedPeriod: String,
        observedDays: Int,
    ): Double? {
        if (totalBlockedValue <= 0.0 || totalRawRequests < MIN_REQUESTS_FOR_PROJECTION) return null
        val basisDays = when {
            selectedPeriod == DnsDataValueStatsStore.PERIOD_7D -> 7.0
            selectedPeriod == DnsDataValueStatsStore.PERIOD_30D -> 30.0
            selectedPeriod == DnsDataValueStatsStore.PERIOD_ALL -> if (observedDays >= 2) observedDays.toDouble() else return null
            DnsDataValueStatsStore.parseCustomRange(selectedPeriod) != null -> {
                val span = customRangeSpanDays(selectedPeriod) ?: return null
                if (span < 3L) return null
                span.toDouble()
            }
            else -> return null
        }
        return totalBlockedValue * (365.0 / basisDays)
    }

    private fun customRangeSpanDays(period: String): Long? {
        val range = DnsDataValueStatsStore.parseCustomRange(period) ?: return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val start = fmt.parse(range.first)?.time ?: return null
            val end = fmt.parse(range.second)?.time ?: return null
            if (end < start) return null
            ((end - start) / MILLIS_PER_DAY) + 1L
        } catch (_: Exception) {
            null
        }
    }

    fun handleUserAction(
        context: Context,
        actionId: String,
        payloadJson: String,
        allowAdTrackerBlocking: Boolean = false,
    ): String {
        val store = DnsShieldStore(context)
        val engine = DnsShieldEngine.getInstance(context, allowAdTrackerBlocking = allowAdTrackerBlocking)
        val payload = try {
            if (payloadJson.isNotBlank()) JSONObject(payloadJson) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }

        var toast: String? = null
        when {
            actionId == ACTION_MIGRATE_HOST_STATE -> {
                val whitelistArr = payload.optJSONArray("whitelisted_domains")
                if (whitelistArr != null) {
                    for (i in 0 until whitelistArr.length()) {
                        val dom = whitelistArr.optString(i, "").trim()
                        if (dom.isNotEmpty()) store.addWhitelistedDomain(dom)
                    }
                }
                if (allowAdTrackerBlocking) {
                    val blacklistArr = payload.optJSONArray("blacklisted_domains")
                    if (blacklistArr != null) {
                        for (i in 0 until blacklistArr.length()) {
                            val dom = blacklistArr.optString(i, "").trim()
                            if (dom.isNotEmpty()) store.addBlacklistedDomain(dom)
                        }
                    }
                }
                val statsJson = payload.optString("data_value_stats_json", "")
                if (statsJson.isNotBlank()) {
                    DnsDataValueStatsStore.getInstance(context).mergeFromSnapshotJson(statsJson)
                }
                engine.reloadAsync()
            }
            actionId == ACTION_TOGGLE_MASTER -> {
                store.isMasterEnabled = payload.optBoolean("checked", !store.isMasterEnabled)
            }
            actionId == ACTION_TOGGLE_CATEGORY -> {
                val catId = payload.optString("item_id", "")
                val selected = payload.optBoolean("selected", true)
                if (catId.isNotEmpty() && (allowAdTrackerBlocking || catId == DnsShieldStore.CAT_MALWARE)) {
                    store.setCategoryEnabled(catId, selected)
                }
            }
            actionId.startsWith("${ACTION_TOGGLE_CATEGORY}_") -> {
                val catId = actionId.removePrefix("${ACTION_TOGGLE_CATEGORY}_")
                val checked = payload.optBoolean("checked", true)
                if (catId.isNotEmpty() && (allowAdTrackerBlocking || catId == DnsShieldStore.CAT_MALWARE)) {
                    store.setCategoryEnabled(catId, checked)
                }
            }
            @Suppress("DEPRECATION")
            actionId == ACTION_SYNC_CATALOGS || actionId == LEGACY_ACTION_SYNC_BLOCKLISTS -> {
                if (allowAdTrackerBlocking) {
                    val res = DnsShieldDomainCatalogUpdater.syncCuratedCatalogs(context)
                    toast = res.message
                }
            }
            actionId == ACTION_ADD_CUSTOM_URL -> {
                if (allowAdTrackerBlocking) {
                    val url = payload.optString("value", "").trim()
                    if (url.isNotEmpty()) {
                        val res = DnsShieldDomainCatalogUpdater.addAndFetchCustomUrl(context, url)
                        toast = res.message
                    }
                }
            }
            actionId.startsWith(ACTION_TOGGLE_CUSTOM_PREFIX) -> {
                if (allowAdTrackerBlocking) {
                    val id = actionId.removePrefix(ACTION_TOGGLE_CUSTOM_PREFIX)
                    store.setCustomSourceEnabled(id, payload.optBoolean("checked", true))
                    engine.reloadAsync()
                }
            }
            actionId.startsWith(ACTION_DELETE_CUSTOM_PREFIX) -> {
                if (allowAdTrackerBlocking) {
                    val id = actionId.removePrefix(ACTION_DELETE_CUSTOM_PREFIX)
                    store.deleteCustomSource(id)
                    engine.reloadAsync()
                }
            }
            actionId == ACTION_ADD_WHITELIST -> {
                val dom = payload.optString("value", "").trim()
                if (dom.isNotEmpty()) store.addWhitelistedDomain(dom)
            }
            actionId.startsWith(ACTION_REMOVE_WHITELIST_PREFIX) -> {
                store.removeWhitelistedDomain(actionId.removePrefix(ACTION_REMOVE_WHITELIST_PREFIX))
            }
            actionId == ACTION_ADD_BLACKLIST -> {
                if (allowAdTrackerBlocking) {
                    val dom = payload.optString("value", "").trim()
                    if (dom.isNotEmpty()) store.addBlacklistedDomain(dom)
                }
            }
            actionId.startsWith(ACTION_REMOVE_BLACKLIST_PREFIX) -> {
                if (allowAdTrackerBlocking) {
                    store.removeBlacklistedDomain(actionId.removePrefix(ACTION_REMOVE_BLACKLIST_PREFIX))
                }
            }
            actionId == ACTION_RESET_EXCEPTIONS -> {
                store.resetAllExceptions()
            }
            actionId == ACTION_DV_SELECT_CATEGORY -> {
                val id = payload.optString("item_id", "").trim()
                if (id in setOf(DnsDataValueStatsStore.FILTER_ALL, DnsDataValueStatsStore.FILTER_TRACKERS, DnsDataValueStatsStore.FILTER_ADS)) {
                    selectedDvCategory = id
                }
            }
            actionId == ACTION_DV_SELECT_PERIOD -> {
                val id = payload.optString("item_id", "").trim()
                if (id in setOf(DnsDataValueStatsStore.PERIOD_TODAY, DnsDataValueStatsStore.PERIOD_7D, DnsDataValueStatsStore.PERIOD_30D, DnsDataValueStatsStore.PERIOD_ALL) ||
                    DnsDataValueStatsStore.parseCustomRange(id) != null
                ) {
                    selectedDvPeriod = id
                }
            }
            actionId == ACTION_DV_RESET -> {
                DnsDataValueStatsStore.getInstance(context).resetAll()
            }
        }
        return buildLayoutJson(context, toastMessage = toast, allowAdTrackerBlocking = allowAdTrackerBlocking)
    }
}
