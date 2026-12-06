# Sentinel Distribution Repository

Official public distribution repository for **AIA Sentinel for Android**.

This repository enables 100% offline-first Sentinel installations to optionally fetch:
1. **Categorized DNS Blocklists** (`blocklists/ads.txt`, `blocklists/trackers.txt`, `blocklists/malware.txt`) verified via `blocklists/manifest.json`.
2. **Signed Android APK Updates** for two channels via `updates/manifest.json` and GitHub Release assets:
   - `release` (`sentinel-release.apk`, tag `release-latest`) — default for all users.
   - `experimental` (`sentinel-experimental.apk`, tag `experimental-latest`) — opt-in testing channel available only in Advanced Mode.
3. **Community Plugin Starter Template** (`sentinel-example-plugin/`) — complete standalone Android Studio project demonstrating `ISentinelPluginService.aidl` and Sentinel's frameless Material 3 dynamic UI schema.

## Security & Verification

Sentinel verifies every download fail-closed before applying it:
- **HTTPS-only** with a strict GitHub host whitelist (`raw.githubusercontent.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`).
- **SHA-256 integrity verification** against `blocklists/manifest.json` and `updates/manifest.json`.
- **APK signing certificate pinning** against the installed app's signing certificate and the official Sentinel release certificate SHA-256 fingerprint:
  ```
  3A:22:66:E4:A5:BB:0F:A9:6A:61:37:41:34:5E:EE:D3:AA:1A:D8:2F:71:17:8E:A3:EC:F4:15:24:83:93:25:C8
  ```
- **Downgrade protection** (`remote.version_code > installed.version_code`).

## Repository Layout

```text
blocklists/
  ads.txt               # Advertisement domains (1 canonical domain per line)
  trackers.txt          # Analytics, telemetry & tracking domains
  malware.txt           # Phishing, malware & C2 domains
  manifest.json         # SHA-256 checksums, domain counts, timestamps
updates/
  manifest.json         # Release & experimental APK metadata and SHA-256 checksums
scripts/
  update_blocklists.py     # Compiles upstream feeds into blocklists/ + manifest.json
  publish_apk.py           # Updates updates/manifest.json and optionally uploads APK to GitHub Releases
sentinel-example-plugin/   # Official starter template for external Sentinel Community Plugins
```

## Maintainer Workflows

### Refresh Blocklists

```bash
python3 scripts/update_blocklists.py
# Optionally sync bundled offline assets into the Android repo:
python3 scripts/update_blocklists.py --sync-assets ../aia-sentinel-android/app/src/main/assets/blocklists
```

### Publish an APK Update

```bash
python3 scripts/publish_apk.py \
  --channel release \
  --apk /path/to/sentinel-release.apk \
  --version-code 1234 \
  --version-name "1234" \
  --notes-en "Stability and filter improvements." \
  --notes-de "Stabilitäts- und Filterverbesserungen." \
  --upload
```
