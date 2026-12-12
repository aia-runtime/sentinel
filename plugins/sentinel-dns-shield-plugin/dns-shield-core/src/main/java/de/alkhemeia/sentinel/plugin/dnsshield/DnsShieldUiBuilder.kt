package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import de.alkhemeia.sentinel.plugin.dnsshield.core.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds Sentinel's frameless Material 3 JSON UI layout (4 tabs: Overview, Data Value, Filter Lists, Exceptions)
 * using Sentinel's canonical `components -> [{ type: "tabs", tabs: [...] }]` schema.
 */
object DnsShieldUiBuilder {

    const val ACTION_TOGGLE_MASTER = "dns_shield_toggle_master"
    const val ACTION_TOGGLE_CATEGORY = "dns_shield_toggle_category"
    const val ACTION_SYNC_BLOCKLISTS = "dns_shield_sync_blocklists"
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

    @Volatile
    private var selectedDvCategory: String = DnsDataValueStatsStore.FILTER_ALL

    @Volatile
    private var selectedDvPeriod: String = DnsDataValueStatsStore.PERIOD_ALL

    fun buildLayoutJson(context: Context, toastMessage: String? = null): String {
        val store = DnsShieldStore(context)
        val engine = DnsShieldEngine.getInstance(context)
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
                put("title", context.getString(R.string.dns_shield_categories_header))
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "switch")
                        put("id", ACTION_TOGGLE_MASTER)
                        put("action_id", ACTION_TOGGLE_MASTER)
                        put("title", context.getString(R.string.dns_shield_master_switch))
                        put("subtitle", context.getString(R.string.dns_shield_master_switch_desc))
                        put("checked", isActive)
                    })
                    put(JSONObject().apply {
                        put("type", "chip_group")
                        put("id", ACTION_TOGGLE_CATEGORY)
                        put("action_id", ACTION_TOGGLE_CATEGORY)
                        put("items", JSONArray().apply {
                            put(chipItem(DnsShieldStore.CAT_ADS, "${context.getString(R.string.dns_shield_cat_ads)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_ADS)})", store.isAdsEnabled, isActive))
                            put(chipItem(DnsShieldStore.CAT_TRACKERS, "${context.getString(R.string.dns_shield_cat_trackers)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_TRACKERS)})", store.isTrackersEnabled, isActive))
                            put(chipItem(DnsShieldStore.CAT_MALWARE, "${context.getString(R.string.dns_shield_cat_malware)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_MALWARE)})", store.isMalwareEnabled, isActive))
                        })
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
                        put("id", ACTION_SYNC_BLOCKLISTS)
                        put("action_id", ACTION_SYNC_BLOCKLISTS)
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
                            put("type", "button")
                            put("id", "$ACTION_DELETE_CUSTOM_PREFIX${src.id}")
                            put("action_id", "$ACTION_DELETE_CUSTOM_PREFIX${src.id}")
                            put("label", "${context.getString(R.string.dns_shield_remove)}: ${src.name}")
                            put("style", "destructive")
                        })
                    }
                })
            })
        }

        val exceptionsComponents = JSONArray().apply {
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
            if (store.getWhitelistedDomains().isNotEmpty() || store.getBlacklistedDomains().isNotEmpty()) {
                put(JSONObject().apply {
                    put("type", "button")
                    put("id", ACTION_RESET_EXCEPTIONS)
                    put("action_id", ACTION_RESET_EXCEPTIONS)
                    put("label", context.getString(R.string.dns_shield_reset_exceptions))
                    put("style", "destructive")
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

        val detailRows = JSONArray().apply {
            put(JSONObject().put("label", context.getString(R.string.dns_shield_dv_protected)).put("value", "${DnsDataValueStatsStore.formatCurrency(snap.totalBlockedValue, locale)} (${snap.totalRawBlocked})"))
            put(JSONObject().put("label", context.getString(R.string.dns_shield_dv_exposed)).put("value", "${DnsDataValueStatsStore.formatCurrency(snap.totalAllowedValue, locale)} (${snap.totalRawAllowed})"))
            put(JSONObject().put("label", context.getString(R.string.dns_shield_dv_saved)).put("value", DnsDataValueStatsStore.formatDataVolume(snap.totalSavedKb, locale)))
        }

        val vendorItems = JSONArray()
        if (snap.rows.isEmpty()) {
            vendorItems.put(JSONObject().put("type", "text").put("text", context.getString(R.string.dns_shield_dv_empty)))
        } else {
            for (row in snap.rows) {
                val valStr = DnsDataValueStatsStore.formatCurrency(row.totalValue, locale)
                val savedStr = DnsDataValueStatsStore.formatDataVolume(row.savedKb, locale)
                vendorItems.put(JSONObject().apply {
                    put("type", "row")
                    put("icon", if (row.category == DnsShieldStore.CAT_ADS) "block" else "visibility_off")
                    put("title", "${row.displayName}  ·  ~$valStr")
                    put("subtitle", context.getString(R.string.dns_shield_dv_row_meta_fmt, row.rawBlocked, row.rawAllowed, savedStr))
                    put("enabled", false)
                })
            }
        }

        return JSONArray().apply {
            put(JSONObject().apply {
                put("type", "protection_header")
                put("icon", "analytics")
                put("title", context.getString(R.string.dns_shield_dv_title))
                put("subtitle", context.getString(R.string.dns_shield_dv_subtitle))
                put("badge_text", DnsDataValueStatsStore.formatCurrency(snap.totalBlockedValue, locale))
                put("badge_style", if (snap.totalRawBlocked > 0L) "active" else "neutral")
                put("detail_rows", detailRows)
            })
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_dv_filter_section))
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "chip_group")
                        put("id", ACTION_DV_SELECT_CATEGORY)
                        put("action_id", ACTION_DV_SELECT_CATEGORY)
                        put("items", JSONArray().apply {
                            put(chipItem(DnsDataValueStatsStore.FILTER_ALL, context.getString(R.string.dns_shield_dv_all), selectedDvCategory == DnsDataValueStatsStore.FILTER_ALL, true))
                            put(chipItem(DnsDataValueStatsStore.FILTER_TRACKERS, context.getString(R.string.dns_shield_cat_trackers), selectedDvCategory == DnsDataValueStatsStore.FILTER_TRACKERS, true))
                            put(chipItem(DnsDataValueStatsStore.FILTER_ADS, context.getString(R.string.dns_shield_cat_ads), selectedDvCategory == DnsDataValueStatsStore.FILTER_ADS, true))
                        })
                    })
                    put(JSONObject().apply {
                        put("type", "chip_group")
                        put("id", ACTION_DV_SELECT_PERIOD)
                        put("action_id", ACTION_DV_SELECT_PERIOD)
                        put("items", JSONArray().apply {
                            put(chipItem(DnsDataValueStatsStore.PERIOD_TODAY, context.getString(R.string.dns_shield_dv_today), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_TODAY, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_7D, context.getString(R.string.dns_shield_dv_7d), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_7D, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_30D, context.getString(R.string.dns_shield_dv_30d), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_30D, true))
                            put(chipItem(DnsDataValueStatsStore.PERIOD_ALL, context.getString(R.string.dns_shield_dv_all), selectedDvPeriod == DnsDataValueStatsStore.PERIOD_ALL, true))
                        })
                    })
                })
            })
            put(JSONObject().apply {
                put("type", "category_group")
                put("title", context.getString(R.string.dns_shield_dv_vendors))
                put("items", vendorItems)
            })
            put(JSONObject().put("type", "text").put("text", context.getString(R.string.dns_shield_dv_disclaimer)))
            if (snap.totalRawBlocked > 0L || snap.totalRawAllowed > 0L) {
                put(JSONObject().apply {
                    put("type", "button")
                    put("id", ACTION_DV_RESET)
                    put("action_id", ACTION_DV_RESET)
                    put("label", context.getString(R.string.dns_shield_dv_reset))
                    put("style", "destructive")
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

    fun handleUserAction(context: Context, actionId: String, payloadJson: String): String {
        val store = DnsShieldStore(context)
        val engine = DnsShieldEngine.getInstance(context)
        val payload = try {
            if (payloadJson.isNotBlank()) JSONObject(payloadJson) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }

        var toast: String? = null
        when {
            actionId == ACTION_TOGGLE_MASTER -> {
                store.isMasterEnabled = payload.optBoolean("checked", !store.isMasterEnabled)
            }
            actionId == ACTION_TOGGLE_CATEGORY -> {
                val catId = payload.optString("item_id", "")
                val selected = payload.optBoolean("selected", true)
                if (catId.isNotEmpty()) store.setCategoryEnabled(catId, selected)
            }
            actionId == ACTION_SYNC_BLOCKLISTS -> {
                val res = DnsShieldBlocklistUpdater.syncCuratedBlocklists(context)
                toast = res.message
            }
            actionId == ACTION_ADD_CUSTOM_URL -> {
                val url = payload.optString("value", "").trim()
                if (url.isNotEmpty()) {
                    val res = DnsShieldBlocklistUpdater.addAndFetchCustomUrl(context, url)
                    toast = res.message
                }
            }
            actionId.startsWith(ACTION_TOGGLE_CUSTOM_PREFIX) -> {
                val id = actionId.removePrefix(ACTION_TOGGLE_CUSTOM_PREFIX)
                store.setCustomSourceEnabled(id, payload.optBoolean("checked", true))
                engine.reloadAsync()
            }
            actionId.startsWith(ACTION_DELETE_CUSTOM_PREFIX) -> {
                val id = actionId.removePrefix(ACTION_DELETE_CUSTOM_PREFIX)
                store.deleteCustomSource(id)
                engine.reloadAsync()
            }
            actionId == ACTION_ADD_WHITELIST -> {
                val dom = payload.optString("value", "").trim()
                if (dom.isNotEmpty()) store.addWhitelistedDomain(dom)
            }
            actionId.startsWith(ACTION_REMOVE_WHITELIST_PREFIX) -> {
                store.removeWhitelistedDomain(actionId.removePrefix(ACTION_REMOVE_WHITELIST_PREFIX))
            }
            actionId == ACTION_ADD_BLACKLIST -> {
                val dom = payload.optString("value", "").trim()
                if (dom.isNotEmpty()) store.addBlacklistedDomain(dom)
            }
            actionId.startsWith(ACTION_REMOVE_BLACKLIST_PREFIX) -> {
                store.removeBlacklistedDomain(actionId.removePrefix(ACTION_REMOVE_BLACKLIST_PREFIX))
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
                if (id in setOf(DnsDataValueStatsStore.PERIOD_TODAY, DnsDataValueStatsStore.PERIOD_7D, DnsDataValueStatsStore.PERIOD_30D, DnsDataValueStatsStore.PERIOD_ALL)) {
                    selectedDvPeriod = id
                }
            }
            actionId == ACTION_DV_RESET -> {
                DnsDataValueStatsStore.getInstance(context).resetAll()
            }
        }
        return buildLayoutJson(context, toastMessage = toast)
    }
}
