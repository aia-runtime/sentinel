package de.alkhemeia.sentinel.plugin.dnsshield

import android.content.Context
import de.alkhemeia.sentinel.plugin.dnsshield.core.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/**
 * Builds Sentinel's frameless Material 3 JSON UI layout (3 tabs: Overview, Filter Lists, Exceptions)
 * and handles user actions for the standalone DNS Shield plugin.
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

    fun buildLayoutJson(context: Context, toastMessage: String? = null): String {
        val store = DnsShieldStore(context)
        val engine = DnsShieldEngine.getInstance(context)
        val isActive = store.isMasterEnabled
        val totalRules = engine.getTotalRuleCount()
        val blockedCount = store.blockedCount

        val overviewTab = JSONObject().apply {
            put("id", "overview")
            put("title", context.getString(R.string.dns_shield_tab_overview))
            put("icon", "shield")
            put("components", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "header_status")
                    put("title", context.getString(R.string.dns_shield_title))
                    put("subtitle", context.getString(R.string.dns_shield_subtitle))
                    put("badge", context.getString(if (isActive) R.string.dns_shield_status_active else R.string.dns_shield_status_paused))
                    put("status", if (isActive) "active" else "inactive")
                    put("icon", "block")
                })
                put(JSONObject().apply {
                    put("type", "switch")
                    put("id", ACTION_TOGGLE_MASTER)
                    put("title", context.getString(R.string.dns_shield_master_switch))
                    put("subtitle", context.getString(R.string.dns_shield_master_switch_desc))
                    put("checked", isActive)
                })
                put(JSONObject().apply {
                    put("type", "metric_row")
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_metric_rules))
                            put("value", "%,d".format(totalRules))
                        })
                        put(JSONObject().apply {
                            put("label", context.getString(R.string.dns_shield_metric_blocked))
                            put("value", "%,d".format(blockedCount))
                        })
                    })
                })
                put(JSONObject().apply {
                    put("type", "section_header")
                    put("title", context.getString(R.string.dns_shield_categories_header))
                })
                put(JSONObject().apply {
                    put("type", "chip_group")
                    put("id", ACTION_TOGGLE_CATEGORY)
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", DnsShieldStore.CAT_ADS)
                            put("label", "${context.getString(R.string.dns_shield_cat_ads)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_ADS)})")
                            put("selected", store.isAdsEnabled)
                        })
                        put(JSONObject().apply {
                            put("id", DnsShieldStore.CAT_TRACKERS)
                            put("label", "${context.getString(R.string.dns_shield_cat_trackers)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_TRACKERS)})")
                            put("selected", store.isTrackersEnabled)
                        })
                        put(JSONObject().apply {
                            put("id", DnsShieldStore.CAT_MALWARE)
                            put("label", "${context.getString(R.string.dns_shield_cat_malware)} (${engine.getCategoryRuleCount(DnsShieldStore.CAT_MALWARE)})")
                            put("selected", store.isMalwareEnabled)
                        })
                    })
                })
            })
        }

        val lastSyncText = if (store.lastSyncMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(store.lastSyncMs))
        } else {
            context.getString(R.string.dns_shield_never_synced)
        }

        val listsTab = JSONObject().apply {
            put("id", "lists")
            put("title", context.getString(R.string.dns_shield_tab_lists))
            put("icon", "list")
            put("components", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "section_header")
                    put("title", context.getString(R.string.dns_shield_curated_lists_header))
                })
                put(JSONObject().apply {
                    put("type", "info_row")
                    put("title", context.getString(R.string.dns_shield_last_sync))
                    put("value", lastSyncText)
                })
                put(JSONObject().apply {
                    put("type", "button")
                    put("id", ACTION_SYNC_BLOCKLISTS)
                    put("label", context.getString(R.string.dns_shield_sync_now))
                    put("style", "tonal")
                })
                put(JSONObject().apply {
                    put("type", "section_header")
                    put("title", context.getString(R.string.dns_shield_custom_lists_header))
                })
                put(JSONObject().apply {
                    put("type", "text_input_action")
                    put("id", ACTION_ADD_CUSTOM_URL)
                    put("placeholder", "https://example.org/hosts.txt")
                    put("action_label", context.getString(R.string.dns_shield_add))
                })
                for (src in store.getCustomSources()) {
                    put(JSONObject().apply {
                        put("type", "switch")
                        put("id", "$ACTION_TOGGLE_CUSTOM_PREFIX${src.id}")
                        put("title", src.name)
                        put("subtitle", "${src.domainCount} domains · ${src.url}")
                        put("checked", src.enabled)
                    })
                    put(JSONObject().apply {
                        put("type", "button")
                        put("id", "$ACTION_DELETE_CUSTOM_PREFIX${src.id}")
                        put("label", "${context.getString(R.string.dns_shield_remove)}: ${src.name}")
                        put("style", "text")
                    })
                }
            })
        }

        val exceptionsTab = JSONObject().apply {
            put("id", "exceptions")
            put("title", context.getString(R.string.dns_shield_tab_exceptions))
            put("icon", "tune")
            put("components", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "section_header")
                    put("title", context.getString(R.string.dns_shield_whitelist_header))
                })
                put(JSONObject().apply {
                    put("type", "text_input_action")
                    put("id", ACTION_ADD_WHITELIST)
                    put("placeholder", "example.com")
                    put("action_label", context.getString(R.string.dns_shield_allow))
                })
                for (dom in store.getWhitelistedDomains().sorted()) {
                    put(JSONObject().apply {
                        put("type", "button")
                        put("id", "$ACTION_REMOVE_WHITELIST_PREFIX$dom")
                        put("label", "✓ $dom (${context.getString(R.string.dns_shield_remove)})")
                        put("style", "text")
                    })
                }
                put(JSONObject().apply {
                    put("type", "section_header")
                    put("title", context.getString(R.string.dns_shield_blacklist_header))
                })
                put(JSONObject().apply {
                    put("type", "text_input_action")
                    put("id", ACTION_ADD_BLACKLIST)
                    put("placeholder", "tracker.example.com")
                    put("action_label", context.getString(R.string.dns_shield_block))
                })
                for (dom in store.getBlacklistedDomains().sorted()) {
                    put(JSONObject().apply {
                        put("type", "button")
                        put("id", "$ACTION_REMOVE_BLACKLIST_PREFIX$dom")
                        put("label", "✕ $dom (${context.getString(R.string.dns_shield_remove)})")
                        put("style", "text")
                    })
                }
                if (store.getWhitelistedDomains().isNotEmpty() || store.getBlacklistedDomains().isNotEmpty()) {
                    put(JSONObject().apply {
                        put("type", "button")
                        put("id", ACTION_RESET_EXCEPTIONS)
                        put("label", context.getString(R.string.dns_shield_reset_exceptions))
                        put("style", "outlined")
                    })
                }
            })
        }

        return JSONObject().apply {
            put("screen_title", context.getString(R.string.dns_shield_title))
            put("tabs", JSONArray().apply {
                put(overviewTab)
                put(listsTab)
                put(exceptionsTab)
            })
            if (!toastMessage.isNullOrBlank()) {
                put("toast", toastMessage)
            }
        }.toString()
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
        }
        return buildLayoutJson(context, toastMessage = toast)
    }
}
