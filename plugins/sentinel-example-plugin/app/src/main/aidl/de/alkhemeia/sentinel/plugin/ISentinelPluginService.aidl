// ISentinelPluginService.aidl
package de.alkhemeia.sentinel.plugin;

interface ISentinelPluginService {
    String getPluginMetadataJson();
    String getScreenLayoutJson();
    String onUserAction(String actionId, String payloadJson);
    String getPluginDiagnosticsJson();
    String getNotificationSettingsJson();
    String onNotificationSettingChanged(String groupId, String field, String value);
    boolean isDnsFilterActive();
    String evaluateDnsDomain(String domain, String packageName);
}
