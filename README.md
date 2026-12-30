# Sentinel Distribution Repository

Official public distribution repository for **Sentinel for Android**.

This repository enables 100% offline-first Sentinel installations to optionally fetch:
1. **Categorized Domain Catalogs** (`domain_catalog/ads.txt`, `domain_catalog/trackers.txt`, `domain_catalog/malware.txt`) verified via `domain_catalog/manifest.json`.
2. **Signed Android APK Updates** for two channels via `updates/manifest.json` and GitHub Release assets:
   - `release` (`sentinel-release.apk`, tag `release-latest`) — default for all users.
   - `experimental` (`sentinel-experimental.apk`, tag `experimental-latest`) — opt-in testing channel available only in Advanced Mode.
3. **Open-Source Plugins** (`plugins/`):
   - `plugins/sentinel-example-plugin/` — complete standalone Android Studio starter template demonstrating `ISentinelPluginService.aidl` and Sentinel's frameless Material 3 dynamic UI schema.
   - `plugins/sentinel-dns-shield-plugin/` — standalone DNS Shield plugin (`:dns-shield-core` library + installable `:dns-shield-app` APK).

## Security & Verification

Sentinel verifies every download fail-closed before applying it:
- **HTTPS-only** with a strict GitHub host whitelist (`raw.githubusercontent.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`).
- **SHA-256 integrity verification** against `domain_catalog/manifest.json` and `updates/manifest.json`.
- **APK signing certificate pinning** against the installed app's signing certificate and the official Sentinel release certificate SHA-256 fingerprint:
  ```
  3A:22:66:E4:A5:BB:0F:A9:6A:61:37:41:34:5E:EE:D3:AA:1A:D8:2F:71:17:8E:A3:EC:F4:15:24:83:93:25:C8
  ```
- **Downgrade protection** (`remote.version_code > installed.version_code`).

## Repository Layout

```text
docs/
  PRIVACY.md               # Privacy Policy (EN, plus PRIVACY.{de,es,fr}.md)
domain_catalog/
  ads.txt                  # Advertisement domains (1 canonical domain per line)
  trackers.txt             # Analytics, telemetry & tracking domains
  malware.txt              # Phishing, malware & C2 domains
  manifest.json            # SHA-256 checksums, domain counts, timestamps
updates/
  manifest.json            # Release & experimental APK metadata and SHA-256 checksums
plugins/
  sentinel-example-plugin/     # Official starter template for external Sentinel Community Plugins
  sentinel-dns-shield-plugin/  # Standalone DNS Shield plugin (library + installable APK)
```

## Privacy Policy

- [English](docs/PRIVACY.md)
- [Deutsch](docs/PRIVACY.de.md)
- [Español](docs/PRIVACY.es.md)
- [Français](docs/PRIVACY.fr.md)
