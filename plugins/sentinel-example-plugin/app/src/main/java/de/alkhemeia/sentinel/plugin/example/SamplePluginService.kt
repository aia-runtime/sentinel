package de.alkhemeia.sentinel.plugin.example

import android.app.Service
import android.content.Intent
import android.os.IBinder
import de.alkhemeia.sentinel.plugin.ISentinelPluginService
import org.json.JSONArray
import org.json.JSONObject

/**
 * SamplePluginService — Interactive reference plugin for Sentinel Android.
 *
 * Demonstrates the frameless Material 3 dynamic UI schema (`protection_header`,
 * `category_section`, `row`, `divider`, and `host_action` bridges) over AIDL IPC.
 */
class SamplePluginService : Service() {

    private var pingCount = 0
    private var isMonitoringActive = true
    private var targetHost = DEFAULT_TARGET_HOST
    private var notifyMasterEnabled = true
    private var notifyMode = "POPUP"
    private var notifySoundEnabled = false

    private val binder = object : ISentinelPluginService.Stub() {
        /**
         * Returns static plugin metadata (localized title, subtitle, vendor, version)
         * displayed in Sentinel's plugin list.
         */
        override fun getPluginMetadataJson(): String {
            val svc = this@SamplePluginService
            return JSONObject().apply {
                put("title", svc.getString(R.string.plugin_title))
                put("subtitle", svc.getString(R.string.plugin_subtitle))
                put("subtitle_advanced", svc.getString(R.string.plugin_subtitle_advanced))
                put("description", svc.getString(R.string.plugin_description))
                put("description_advanced", svc.getString(R.string.plugin_description_advanced))
                put("vendor", svc.getString(R.string.plugin_vendor))
                put("version", PLUGIN_VERSION)
            }.toString()
        }

        /**
         * Returns the current Material 3 dynamic UI tree as JSON whenever Sentinel
         * opens or refreshes the plugin screen.
         */
        override fun getScreenLayoutJson(): String {
            return buildLayoutJson(toastMessage = null)
        }

        /**
         * Handles user interactions (toggles, buttons, text inputs) dispatched from
         * Sentinel's UI and returns the updated layout JSON.
         */
        override fun onUserAction(actionId: String, payloadJson: String): String {
            val svc = this@SamplePluginService
            var toastMessage: String? = null
            val payload = try {
                if (payloadJson.isNotBlank()) JSONObject(payloadJson) else JSONObject()
            } catch (_: Exception) {
                JSONObject()
            }

            when (actionId) {
                ACTION_TOGGLE_MONITORING -> {
                    isMonitoringActive = payload.optBoolean("checked", !isMonitoringActive)
                }
                ACTION_RUN_PING -> {
                    pingCount++
                    toastMessage = svc.getString(R.string.toast_ping_completed, targetHost, pingCount)
                }
                ACTION_UPDATE_HOST -> {
                    val newHost = payload.optString("value", "").trim()
                    if (newHost.isNotEmpty()) {
                        targetHost = newHost
                        toastMessage = svc.getString(R.string.toast_host_updated, targetHost)
                    }
                }
            }
            return buildLayoutJson(toastMessage = toastMessage)
        }

        /**
         * Community plugins do not transmit diagnostic telemetry and return an empty JSON object.
         */
        override fun getPluginDiagnosticsJson(): String = "{}"

        /**
         * Returns structured notification settings JSON surfaced in Sentinel's Settings -> Notifications screen.
         */
        override fun getNotificationSettingsJson(): String = buildNotificationSettingsJson()

        /**
         * Updates notification settings when toggled in Sentinel's generic PluginNotificationSettingsSheet.
         */
        override fun onNotificationSettingChanged(groupId: String, field: String, value: String): String {
            when (field) {
                "master" -> notifyMasterEnabled = value.equals("true", ignoreCase = true)
                "mode" -> if (value in setOf("POPUP", "SILENT", "DISABLED")) notifyMode = value
                "sound" -> notifySoundEnabled = value.equals("true", ignoreCase = true)
            }
            return buildNotificationSettingsJson()
        }

        /**
         * Optional DNS filtering hook: return false when this plugin does not filter DNS queries.
         */
        override fun isDnsFilterActive(): Boolean = false

        /**
         * Optional DNS domain evaluation: return an empty string to allow the domain.
         */
        override fun evaluateDnsDomain(domain: String?, packageName: String?): String = ""
    }

    private fun buildNotificationSettingsJson(): String {
        val svc = this@SamplePluginService
        val title = svc.getString(R.string.plugin_title)
        val subtitle = when (notifyMode) {
            "DISABLED" -> "Off"
            "SILENT" -> if (notifySoundEnabled) "Silent • Sound on" else "Silent • Sound off"
            else -> if (notifySoundEnabled) "Banner • Sound on" else "Banner • Sound off"
        }
        return JSONObject().apply {
            put("entry", JSONObject().apply {
                put("id", "sample_alerts")
                put("title", title)
                put("subtitle", subtitle)
                put("iconIdentifier", "notifications")
            })
            put("sheet", JSONObject().apply {
                put("title", title)
                put("iconIdentifier", "notifications")
                put("groups", JSONArray().apply {
                    put(JSONObject().apply {
                        put("groupId", "default")
                        put("masterEnabled", notifyMasterEnabled)
                        put("masterSubtitle", svc.getString(R.string.plugin_subtitle))
                        put("selectedMode", notifyMode)
                        put("soundEnabled", notifySoundEnabled)
                    })
                })
            })
        }.toString()
    }

    private fun buildLayoutJson(toastMessage: String?): String {
        val svc = this@SamplePluginService
        return JSONObject().apply {
            if (!toastMessage.isNullOrEmpty()) {
                put("toast_message", toastMessage)
            }
            put("components", JSONArray().apply {
                // 1. Frameless SentinelProtectionHeader with full-width description, interactive toggle badge, and detail rows
                put(JSONObject().apply {
                    put("type", "protection_header")
                    put("icon", "build")
                    put("title", svc.getString(R.string.plugin_title))
                    put(
                        "description",
                        if (isMonitoringActive) {
                            svc.getString(R.string.header_subtitle_active)
                        } else {
                            svc.getString(R.string.header_subtitle_inactive)
                        }
                    )
                    put(
                        "badge_text",
                        if (isMonitoringActive) {
                            svc.getString(R.string.header_status_active)
                        } else {
                            svc.getString(R.string.header_status_inactive)
                        }
                    )
                    put("badge_style", if (isMonitoringActive) "active" else "error")
                    put("badge_icon", if (isMonitoringActive) "shield" else "block")
                    put("badge_action_id", ACTION_TOGGLE_MONITORING)
                    put("badge_payload", JSONObject().put("checked", !isMonitoringActive))
                    put("detail_rows", JSONArray().apply {
                        put(JSONObject().apply {
                            put("label", svc.getString(R.string.detail_target_host))
                            put("value", targetHost)
                        })
                        put(JSONObject().apply {
                            put("label", svc.getString(R.string.detail_executed_pings))
                            put("value", svc.getString(R.string.detail_executed_pings_val, pingCount))
                        })
                    })
                })

                // 2. Frameless Category Section with interactive rows & host_action bridges
                put(JSONObject().apply {
                    put("type", "category_section")
                    put("title", svc.getString(R.string.cat_interactive_tools))
                    put("items", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "row")
                            put("title", svc.getString(R.string.row_run_ping_title))
                            put("subtitle", svc.getString(R.string.row_run_ping_subtitle, targetHost, pingCount))
                            put("icon", "refresh")
                            put("enabled", isMonitoringActive)
                            put("action_id", ACTION_RUN_PING)
                        })
                        put(JSONObject().apply {
                            put("type", "divider")
                        })
                        put(JSONObject().apply {
                            put("type", "row")
                            put("title", svc.getString(R.string.row_change_host_title))
                            put("subtitle", svc.getString(R.string.row_change_host_subtitle, targetHost))
                            put("icon", "edit")
                            put("action_id", ACTION_UPDATE_HOST)
                            put("host_action", JSONObject().apply {
                                put("type", "dialog_input")
                                put("dialog_title", svc.getString(R.string.dialog_change_host_title))
                                put("input_label", svc.getString(R.string.dialog_change_host_label))
                                put("initial_value", targetHost)
                                put("confirm_text", svc.getString(R.string.btn_save))
                                put("cancel_text", svc.getString(R.string.btn_cancel))
                            })
                        })
                        put(JSONObject().apply {
                            put("type", "divider")
                        })
                        put(JSONObject().apply {
                            put("type", "row")
                            put("visibility", "advanced_only")
                            put("title", svc.getString(R.string.row_copy_host_title, targetHost))
                            put("subtitle", svc.getString(R.string.row_copy_host_subtitle))
                            put("icon", "copy")
                            put("action_id", ACTION_COPY_HOST)
                            put("host_action", JSONObject().apply {
                                put("type", "clipboard_copy")
                                put("label", svc.getString(R.string.detail_target_host))
                                put("text", targetHost)
                                put("toast", svc.getString(R.string.toast_host_copied, targetHost))
                            })
                        })
                    })
                })
            })
        }.toString()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    companion object {
        private const val PLUGIN_VERSION = "1.0.0"
        private const val DEFAULT_TARGET_HOST = "1.1.1.1"
        private const val ACTION_TOGGLE_MONITORING = "toggle_monitoring"
        private const val ACTION_RUN_PING = "btn_ping"
        private const val ACTION_UPDATE_HOST = "update_host"
        private const val ACTION_COPY_HOST = "copy_host"
    }
}
