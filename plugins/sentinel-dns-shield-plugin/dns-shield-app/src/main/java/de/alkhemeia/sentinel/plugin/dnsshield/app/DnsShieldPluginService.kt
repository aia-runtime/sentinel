package de.alkhemeia.sentinel.plugin.dnsshield.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import de.alkhemeia.sentinel.plugin.ISentinelPluginService
import de.alkhemeia.sentinel.plugin.dnsshield.DnsShieldEngine
import de.alkhemeia.sentinel.plugin.dnsshield.DnsShieldStore
import de.alkhemeia.sentinel.plugin.dnsshield.DnsShieldUiBuilder
import de.alkhemeia.sentinel.plugin.dnsshield.core.R
import org.json.JSONArray
import org.json.JSONObject

/**
 * Standalone Sentinel external plugin service for DNS Shield.
 * Exposes Material 3 JSON UI, user actions, and Layer-2 DNS domain evaluation over Binder IPC.
 */
class DnsShieldPluginService : Service() {

    private val binder = object : ISentinelPluginService.Stub() {
        override fun getPluginMetadataJson(): String = JSONObject().apply {
            put("title", getString(R.string.dns_shield_title))
            put("subtitle", getString(R.string.dns_shield_subtitle))
            put("vendor", "alkhemeia.de")
            put("version", "1.0.0")
            put("capabilities", JSONArray(listOf("dns_filter", "security_alerts")))
        }.toString()

        override fun getScreenLayoutJson(): String =
            DnsShieldUiBuilder.buildLayoutJson(
                context = this@DnsShieldPluginService,
                allowAdTrackerBlocking = true,
            )

        override fun onUserAction(actionId: String, payloadJson: String): String =
            DnsShieldUiBuilder.handleUserAction(
                context = this@DnsShieldPluginService,
                actionId = actionId,
                payloadJson = payloadJson,
                allowAdTrackerBlocking = true,
            )

        override fun getPluginDiagnosticsJson(): String {
            val engine = DnsShieldEngine.getInstance(this@DnsShieldPluginService, allowAdTrackerBlocking = true)
            val store = DnsShieldStore(this@DnsShieldPluginService)
            return JSONObject().apply {
                put("active", engine.isActive())
                put("rules", engine.getTotalRuleCount())
                put("blocked", store.blockedCount)
            }.toString()
        }

        override fun isDnsFilterActive(): Boolean =
            DnsShieldEngine.getInstance(this@DnsShieldPluginService, allowAdTrackerBlocking = true).isActive()

        override fun evaluateDnsDomain(domain: String, packageName: String?): String =
            DnsShieldEngine.getInstance(this@DnsShieldPluginService, allowAdTrackerBlocking = true)
                .evaluateDomain(domain)
                .orEmpty()
    }

    override fun onCreate() {
        super.onCreate()
        DnsShieldEngine.getInstance(this, allowAdTrackerBlocking = true).reloadAsync()
    }

    override fun onBind(intent: Intent?): IBinder = binder
}
