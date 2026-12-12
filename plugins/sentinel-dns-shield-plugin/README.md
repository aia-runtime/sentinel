# Sentinel DNS Shield Plugin

Standalone open-source DNS filter plugin for **Sentinel for Android**.

## Modules
- `dns-shield-core` — Android library containing the local DNS matching engine, curated blocklists (`ads`, `trackers`, `malware`), custom HTTPS blocklist support, whitelist/blacklist rules, 4-language resources, and Material 3 JSON UI builder.
- `dns-shield-app` — Standalone installable Android APK (`de.alkhemeia.sentinel.plugin.dnsshield`) exposing `DnsShieldPluginService` via Sentinel's `ISentinelPluginService` Binder IPC and a Quick Settings tile.

## Build & Test
```bash
./gradlew :dns-shield-core:testDebugUnitTest :dns-shield-app:assembleRelease
```
The signed APK is generated at `dns-shield-app/build/outputs/apk/release/dns-shield-app-release.apk`.
