package de.alkhemeia.sentinel.plugin.example

import org.junit.Assert.assertEquals
import org.junit.Test

class SamplePluginTest {
    @Test
    fun pluginPackageNameMatchesNamespace() {
        assertEquals("de.alkhemeia.sentinel.plugin.example", SamplePluginService::class.java.packageName)
    }

    @Test
    fun aidlInterfaceDeclaresDiagnosticsMethod() {
        val method = de.alkhemeia.sentinel.plugin.ISentinelPluginService::class.java
            .getDeclaredMethod("getPluginDiagnosticsJson")
        assertEquals(String::class.java, method.returnType)
    }

    @Test
    fun aidlInterfaceDeclaresNotificationSettingsMethods() {
        val getMethod = de.alkhemeia.sentinel.plugin.ISentinelPluginService::class.java
            .getDeclaredMethod("getNotificationSettingsJson")
        assertEquals(String::class.java, getMethod.returnType)

        val updateMethod = de.alkhemeia.sentinel.plugin.ISentinelPluginService::class.java
            .getDeclaredMethod(
                "onNotificationSettingChanged",
                String::class.java,
                String::class.java,
                String::class.java,
            )
        assertEquals(String::class.java, updateMethod.returnType)
    }
}
