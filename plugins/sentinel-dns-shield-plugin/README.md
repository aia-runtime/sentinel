# Sentinel DNS Shield Plugin

Standalone open-source DNS filter plugin for **Sentinel for Android**.

## Modules
- `dns-shield-core` — Android library containing the local DNS matching engine (defaulting fail-closed to **Observe-Only** for ads & trackers), curated `domain_catalog/` assets (`domains_ads.txt`, `domains_trackers.txt`, `domains_malware.txt`, `vendors.json`), custom HTTPS blocklist support, whitelist/blacklist rules, idempotent host-state migration (`__sentinel_migrate_state__`), 4-language resources, and Material 3 JSON UI builder.
- `dns-shield-app` — Standalone installable GitHub Android APK (`de.alkhemeia.sentinel.plugin.dnsshield`) that explicitly enables full ad/tracker/custom blocking (`allowAdTrackerBlocking = true`), exposes `DnsShieldPluginService` via Sentinel's `ISentinelPluginService` Binder IPC, and provides a Quick Settings tile.

## Build & Test
```bash
./gradlew :dns-shield-core:testDebugUnitTest :dns-shield-app:assembleRelease
```
The signed APK is generated at `dns-shield-app/build/outputs/apk/release/dns-shield-app-release.apk`.
