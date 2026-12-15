# Privacy Policy — Sentinel for Android

**Languages:** **English** | [Deutsch](PRIVACY.de.md) | [Español](PRIVACY.es.md) | [Français](PRIVACY.fr.md)

*Last updated: December 2026*

## 1. Controller

**alkhemeia.de**  
Email: [alkhemeia.de@gmail.com](mailto:alkhemeia.de@gmail.com)

## 2. Core Principle: 100% Offline-First

Sentinel for Android is designed as a **strictly local, privacy-first firewall and network protection app**.

- **No proprietary backend:** Sentinel does not operate any central server.
- **No user accounts:** No registration, login, or personal profile is required.
- **No tracking, analytics, or advertising:** Sentinel contains no ad SDKs, no crash-reporting SDKs, and no telemetry uploads.
- **No data selling or sharing:** We never collect, store, or process your personal data on external servers.

## 3. Data Stored Locally on Your Device

All operational data remains exclusively inside Sentinel's private app storage on your Android device and never leaves it:

- Per-app firewall rules (Allow, Block, Foreground-Only) and default policies
- Local connection & DNS block logs (automatically rotated on-device)
- Local DNS filter lists (GitHub Edition: bundled filter lists plus any custom lists/exceptions you add)
- Sensor monitor history (local camera/microphone access alerts, if enabled)
- App preferences (language, display settings, update channel)

You can inspect or delete all local data at any time via **Settings → System → Clear all data**, or by uninstalling Sentinel.

## 4. Optional User-Initiated External Connections

Out of the box, Sentinel makes **zero background network connections**. External services are contacted **only** when you explicitly trigger an action or enable an optional feature:

1. **GitHub (`github.com`, `raw.githubusercontent.com`, `release-assets.githubusercontent.com`):**
   - Used when you open this Privacy Policy in-app, or (GitHub Edition only) when you manually check for app updates, enable optional automatic update checks, or manually update curated filter lists.
   - Technically, your device's IP address and standard HTTPS request headers are transmitted to GitHub, Inc. See the [GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
2. **Encrypted DNS (DNS-over-HTTPS / DoH):**
   - If you configure an encrypted upstream DNS resolver (e.g., Cloudflare, Quad9, or a custom DoH server), DNS queries are sent directly to that resolver under its respective privacy policy.
3. **Tor Network (Tor Plugin):**
   - If you pair and enable the optional Tor plugin, traffic for selected apps is routed through the public Tor network.
4. **WireGuard VPN (WireGuard Plugin):**
   - If you import your own WireGuard configuration, traffic is routed exclusively to the WireGuard server you configured.
5. **Custom Filter List URLs (DNS Shield, GitHub Edition):**
   - If you manually add third-party HTTPS filter list URLs, Sentinel downloads those lists directly from the hosts you specified.
6. **Optional Project Support (Google Play Edition):**
   - Voluntary one-time or recurring support contributions in the Google Play Edition are processed exclusively by Google Play Billing under Google's Privacy Policy. Sentinel receives no payment details.

## 5. Android Permissions Explained

Sentinel requests only permissions strictly required for its local security features:

- **`BIND_VPN_SERVICE` (Android VpnService):** Creates a local, on-device VPN tunnel to inspect and enforce per-app firewall rules and local DNS sinkholing without root access. Traffic is not routed to any Sentinel server.
- **`QUERY_ALL_PACKAGES`:** Lists installed apps so you can configure per-app firewall rules and see which app initiated a connection. This list is never transmitted off your device.
- **`PACKAGE_USAGE_STATS` (optional):** Used locally to determine which app is currently in the foreground (for *Foreground-Only* firewall rules and camera/microphone sensor alerts).
- **`CAMERA` (optional):** Used only on-device when scanning a WireGuard QR code or monitoring camera access status. No photos or videos are recorded or transmitted.
- **`POST_NOTIFICATIONS`:** Displays local firewall, tracker, sensor, and opt-in update notifications.
- **`REQUEST_INSTALL_PACKAGES` (GitHub Edition only, optional):** Used only when you explicitly confirm installing a verified Sentinel APK update downloaded from GitHub Releases. Not requested in the Google Play Edition.
- **`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`:** Detects network switches and local Wi-Fi DNS integrity checks.
- **`ACCESS_LOCAL_NETWORK` (Android 17+, optional):** Used solely to forward traffic from your allowed apps to devices on your local Wi-Fi network (such as routers, printers, or NAS systems) through the Full-Tunnel VPN. Sentinel performs no local network scanning, no device fingerprinting, and never transmits local network data to third parties.
- **`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`:** Keeps the local firewall active reliably in the background and after device restarts.

## 6. Your Rights under GDPR

Because Sentinel does not collect or store any personal data on external servers, we do not hold personal data about you that could be accessed, rectified, or erased remotely. You have full direct control over all local data on your device at all times.

If you contact us by email, we will use your message solely to respond to your inquiry and delete it once resolved, unless statutory retention obligations apply. Under the GDPR, you have the right to access, rectification, erasure, restriction of processing, and to lodge a complaint with a supervisory data protection authority.

## 7. Changes to This Privacy Policy

We may update this Privacy Policy if Sentinel's functionality changes. The latest version is always published in this repository under `PRIVACY.md`.
