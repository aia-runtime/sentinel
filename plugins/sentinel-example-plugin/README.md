# Sentinel — Example Plugin

Official Starter Template for building third-party **Sentinel Android** Community Plugins.

Repository: `https://github.com/aia-runtime/sentinel` (`plugins/sentinel-example-plugin/`)

---

## Overview

This repository provides a complete, runnable Android Studio project demonstrating how to create an external Community Plugin for **Sentinel Android** using Remote IPC Services (`ISentinelPluginService.aidl`) and Sentinel's frameless Material 3 dynamic UI schema.

---

## How It Works

1. **Service Registration (`AndroidManifest.xml`):**
   ```xml
   <service
       android:name="de.alkhemeia.sentinel.plugin.example.SamplePluginService"
       android:exported="true">
       <intent-filter>
           <action android:name="de.alkhemeia.sentinel.intent.action.PLUGIN" />
       </intent-filter>

       <meta-data android:name="de.alkhemeia.sentinel.plugin.TITLE" android:value="@string/plugin_title" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.SUBTITLE" android:value="@string/plugin_subtitle" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.SUBTITLE_ADVANCED" android:value="@string/plugin_subtitle_advanced" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.DESCRIPTION" android:value="@string/plugin_description" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.DESCRIPTION_ADVANCED" android:value="@string/plugin_description_advanced" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.ICON" android:value="build" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.CATEGORY" android:value="@string/plugin_category" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.VENDOR" android:value="@string/plugin_vendor" />
       <meta-data android:name="de.alkhemeia.sentinel.plugin.VERSION" android:value="1.0.0" />
   </service>
   ```

2. **AIDL Interface (`ISentinelPluginService.aidl`):**
   The service implements `ISentinelPluginService.Stub`, returning JSON-encoded Material 3 UI schemas via `getScreenLayoutJson()`, handling user interactions via `onUserAction(actionId, payloadJson)`, returning `"{}"` from `getPluginDiagnosticsJson()` (third-party community plugins never report diagnostics), and optionally contributing structured notification settings via `getNotificationSettingsJson()` and `onNotificationSettingChanged(groupId, field, value)` (rendered in Sentinel's generic `PluginNotificationSettingsSheet` under *Settings -> Notifications*).

3. **Frameless Material 3 UI Schema Components:**
   - `protection_header`: Renders a `SentinelProtectionHeader` with status badge (`badge_text`, `badge_style`), optional full-width body `description` (supports `description_advanced`, no 2-line truncation), optional interactive badge (`badge_icon`, `badge_action_id`, `badge_payload`), and `detail_rows`.
   - `category_section` / `category_group`: Frameless section with `SentinelCategoryHeader` and nested `items`.
   - `tabs`: Multi-tab navigation bar (`SentinelTabRow`) with per-tab `label`, optional `icon`, optional `badge_count`, and nested `components`. Tab labels are automatically sanitized and truncated by Sentinel Core to **16 characters** (including trailing `…`), with an additional `160.dp` visual cap for scrollable tabs.
   - `toggle_chip_grid`: Compact multi-column toggle chip grid (`columns: 1..4`, `items: [{id, label, icon, selected, enabled}]`) sending `{"item_id": "...", "selected": true/false}`.
   - `dropdown`: Compact dropdown selector with `items: [{id, label, icon, selected, host_action}]` sending `{"item_id": "...", "selected_id": "..."}`.
   - `dropdown_row`: Horizontal row of equal-width `dropdown` selectors with `items` (or `dropdowns`) containing nested `dropdown` objects (each with its own `action_id` and `items`).
   - `compact_pill_toggle`: Single-row title with an interactive pill toggle on the right (`checked`, `active_label`, `inactive_label`, `active_icon`, `inactive_icon`).
   - `metric_pie_row`: Compact analytics row with a proportional mini pie chart (`title`, `subtitle`, `value`, `share: 0.0..1.0`, `accent: "primary" | "ads" | "error"`).
   - `action_list_row`: List row with status pill (`badge_text`, `badge_style`), optional `error_detail`, main click action, and trailing icon action (`trailing_icon`, `trailing_action_id`, `trailing_host_action`).
   - `collapsible_section`: Expandable section with `title`, optional `badge_count`, `expanded` default, and nested `components`/`items`.
   - `progress_bar`: `LinearProgressIndicator` with `progress` (`0.0..1.0`) and optional `label`.
   - `button`: Full-width Material 3 `Button` or `OutlinedButton` (`style: "primary" | "outlined" | "destructive"`) with `action_id` and optional `host_action`.
   - `row` / `clickable_row`: Interactive `SentinelPreferenceClickableRow` with optional `trailing_icon` and `host_action`.
   - `switch`: Interactive `SentinelPreferenceSwitchRow` with optional `host_action` (triggered when enabling requires a host permission dialog).
   - `app_row`: Displays an installed Android app with its icon, localized label, subtitle, and click action (`action_id` or `host_action`).
   - `empty_state`: Subtle flat empty-state banner (`SentinelEmptyStateBanner`).
   - `caption` / `footnote`: Muted secondary footnote text (supports `text_advanced`).
   - `badge`: Status badge (`SentinelStatusBadge`) with `style: "active" | "warning" | "error" | "primary"`.
   - `divider`: Standard `SentinelItemDivider`.
   - Supported icon identifiers include `shield`, `security`, `sensors`, `videocam`, `mic`, `wifi`, `vpn_key`, `notifications`, `notifications_off`, `volume_up`, `build`, `extension`, `refresh`, `edit`, `delete`, `copy`, `info`, `warning`, `check`, `public`, `language`, `file`, `image`, `qr_code`, `analytics`, `filter_alt`, `date_range`, `block`, `tune`, `link`, `folder_open`, `add_circle`.
   - Simple & Advanced Mode adaptation: Every text field (`title`, `subtitle`, `description`, `label`, `text`, `badge_text`, `value`, plus `host_action` dialog texts) supports an optional `*_advanced` override (falling back to Simple when omitted). Any component, tab, chip, or `detail_rows` item may declare `"visibility": "all" | "advanced_only" | "simple_only"`.
   - Live polling: Set `"refresh_interval_ms": 1000` at the root JSON object to automatically refresh `getScreenLayoutJson()` while the plugin screen is open.
   - `host_action` bridges: Native host capabilities such as `clipboard_copy`, `dialog_input` (supports optional `multiline: true`), `dialog_confirm` (supports optional `payload` JSON forwarded on confirm), `dialog_select`, `dialog_date_range`, `open_app_detail`, `request_usage_stats_permission`, `open_oem_power_settings`, `pick_text_file`, `pick_blocklist_files`, `pick_qr_image`, and `scan_qr_camera`.

4. **Embedded Official Plugin Extension Contracts (`:core-api`):**
   - `DnsFilterPluginProvider`: Neutral Layer-2 DNS domain filtering hook queried strictly for paired & enabled plugins.
   - `LiveLogExtensionProvider`: Allows paired & enabled plugins to contribute both filter chips and normalized `PluginLiveLogEntry` records to Sentinel's unified Status Live Log (automatically hidden when unpaired).
   - `SettingsNotificationExtensionProvider`: Allows paired & enabled plugins that emit notifications to contribute their configuration row to *Settings -> Notifications* (automatically hidden when unpaired).
   - `SettingsSectionExtensionProvider`: Allows paired & enabled embedded plugins to contribute dedicated top-level tabs to *Settings* (inserted before the *System* tab, with labels automatically sanitized to max. 16 characters) backed by Sentinel Dynamic UI JSON via `getSettingsTabLayoutJson(...)` and `handleSettingsTabAction(...)`. *(Note: currently available to embedded `:core-api` plugins; external AIDL APKs expose notification settings via `getNotificationSettingsJson()`.)*
   - `PluginLifecycleListener`: Notifies plugins immediately on `onPluginPaired` / `onPluginUnpaired` so background monitors stop fail-closed.

5. **Trust, Zero-Upload Policy & External Updates (`AndroidManifest.xml`):**
   - **Trust-On-First-Use (TOFU) & Signature-Drift Protection:** When a user pairs an external plugin APK, Sentinel displays its package name, developer, and SHA-256 signing certificate fingerprint and pins that certificate. If the installed APK's certificate ever changes, Sentinel refuses to bind and unpairs the plugin fail-closed.
   - **Zero-Upload by Default:** Every paired external plugin APK is automatically blocked from all network access (`MODE_BLOCK`) in Sentinel's firewall. Plugins that legitimately require network access must declare `NETWORK_DIRECTION` (`download`, `upload`, or `both`) and a mandatory English explanation `NETWORK_REASON_EN` (plus optional `DE`/`FR`/`ES`). Users can only approve network access explicitly inside Sentinel's host-controlled security bar in the plugin screen.
   - **Optional External Updates (GitHub Edition only):** Plugins may declare `UPDATE_MANIFEST_URL` (public HTTPS URL), `UPDATE_PLUGIN_ID`, and optionally `UPDATE_CERT_SHA256` (cross-checked against the installed signing cert during pairing). Sentinel verifies downloaded APKs fail-closed against both SHA-256 and the pinned signing certificate.
   ```xml
   <!-- Optional: External plugin updates (HTTPS manifest JSON) -->
   <meta-data android:name="de.alkhemeia.sentinel.plugin.UPDATE_MANIFEST_URL"
              android:value="https://example.com/updates/plugins-manifest.json" />
   <meta-data android:name="de.alkhemeia.sentinel.plugin.UPDATE_PLUGIN_ID"
              android:value="my-plugin" />
   <meta-data android:name="de.alkhemeia.sentinel.plugin.UPDATE_CERT_SHA256"
              android:value="AA:BB:...:FF" />

   <!-- Optional: Required ONLY if the plugin needs Core-approved network access -->
   <meta-data android:name="de.alkhemeia.sentinel.plugin.NETWORK_DIRECTION"
              android:value="download" />
   <meta-data android:name="de.alkhemeia.sentinel.plugin.NETWORK_REASON_EN"
              android:value="Downloads signed filter lists over HTTPS." />
   ```

6. **Sentinel Integration:**
   Install this APK on the same device as Sentinel. Open **Sentinel -> Plugins -> Manage Plugins -> Discover**, tap **Pair**, confirm the Trust Dialog, and launch the plugin directly from the Plugins screen.

## Quickstart (Build & Test)

```bash
./gradlew testDebugUnitTest assembleDebug
```
