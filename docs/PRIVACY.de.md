# Datenschutzerklärung — Sentinel für Android

**Sprachen:** [English](PRIVACY.md) | **Deutsch** | [Español](PRIVACY.es.md) | [Français](PRIVACY.fr.md)

*Stand: Dezember 2026*

## 1. Verantwortlicher

**alkhemeia.de**  
E-Mail: [alkhemeia.de@gmail.com](mailto:alkhemeia.de@gmail.com)

## 2. Grundprinzip: 100 % Offline-First

Sentinel für Android ist als **rein lokale, datenschutzfreundliche Firewall- und Netzwerkschutz-App** konzipiert.

- **Kein eigenes Backend:** Sentinel betreibt keinen eigenen zentralen Server.
- **Keine Nutzerkonten:** Es ist weder eine Registrierung noch ein Login erforderlich.
- **Kein Tracking, keine Analyse, keine Werbung:** Sentinel enthält keine Werbe-SDKs, keine Crash-Reporting-SDKs und keinerlei Telemetrie-Uploads.
- **Keine Weitergabe von Daten:** Wir erheben, speichern oder verarbeiten keine personenbezogenen Daten auf externen Servern.

## 3. Lokal auf deinem Gerät gespeicherte Daten

Alle Betriebsdaten verbleiben ausschließlich im privaten App-Speicher auf deinem Android-Gerät und verlassen dieses niemals:

- App-spezifische Firewall-Regeln (*Erlauben*, *Blockieren*, *Nur im Vordergrund*) und Standard-Regeln
- Lokale Verbindungs- und DNS-Block-Protokolle (automatisch lokal rotiert)
- Lokale DNS-Filterlisten (GitHub-Edition: mitgelieferte Filterlisten sowie eigene Listen/Ausnahmen)
- Lokaler Sensor-Verlauf (Kamera-/Mikrofon-Hinweise, sofern aktiviert)
- App-Einstellungen (Sprache, Darstellung, Update-Kanal)

Du kannst alle lokalen Daten jederzeit direkt in der App unter **Einstellungen → System → Alle Daten löschen** oder durch Deinstallation vollständig entfernen.

## 4. Optionale, nutzergesteuerte externe Verbindungen

Ab Werk stellt Sentinel **keinerlei Hintergrundverbindungen** her. Externe Dienste werden **ausschließlich** kontaktiert, wenn du selbst eine Aktion auslöst oder eine optionale Funktion aktivierst:

1. **GitHub (`github.com`, `raw.githubusercontent.com`, `release-assets.githubusercontent.com`):**
   - Beim Öffnen dieser Datenschutzerklärung in der App sowie (ausschließlich GitHub-Edition) wenn du manuell nach App-Updates suchst, die optionale automatische Update-Prüfung einschaltest oder manuell Standard-Filterlisten aktualisierst.
   - Technisch bedingt werden dabei deine IP-Adresse und Standard-HTTPS-Header an GitHub, Inc. übermittelt. Es gilt die [GitHub-Datenschutzerklärung](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
2. **Verschlüsseltes DNS (DNS-over-HTTPS / DoH):**
   - Wenn du einen verschlüsselten DNS-Resolver (z. B. Cloudflare, Quad9 oder einen eigenen DoH-Server) aktivierst, gehen DNS-Anfragen direkt an diesen Anbieter.
3. **Tor-Netzwerk (Tor-Plugin):**
   - Wenn du das optionale Tor-Plugin aktivierst, wird der Datenverkehr ausgewählter Apps über das öffentliche Tor-Netzwerk geleitet.
4. **WireGuard-VPN (WireGuard-Plugin):**
   - Wenn du eine eigene WireGuard-Konfiguration importierst, verbindet sich die App ausschließlich mit dem von dir eingetragenen WireGuard-Server.
5. **Eigene Filterlisten-URLs (DNS Shield, GitHub-Edition):**
   - Wenn du eigene HTTPS-Filterlisten einträgst, lädt Sentinel diese direkt von den von dir angegebenen Servern.
6. **Freiwillige Projektunterstützung (Google-Play-Edition):**
   - Freiwillige Einmal- oder monatliche Unterstützungen in der Google-Play-Edition werden ausschließlich über Google Play Billing abgewickelt. Sentinel erhält keinerlei Zahlungsdaten.

## 5. Erklärung der Android-Berechtigungen

Sentinel fordert nur Berechtigungen an, die für den lokalen Schutz technisch erforderlich sind:

- **`BIND_VPN_SERVICE` (Android VpnService):** Erstellt einen rein lokalen VPN-Tunnel auf dem Gerät, um App-Firewall-Regeln und lokales DNS-Filtering ohne Root umzusetzen. Es erfolgt keine Weiterleitung an Sentinel-Server.
- **`QUERY_ALL_PACKAGES`:** Listet installierte Apps auf, damit du pro App Firewall-Regeln festlegen und blockierte Verbindungen zuordnen kannst. Diese Liste verlässt dein Gerät niemals.
- **`PACKAGE_USAGE_STATS` (optional):** Erkennt lokal, welche App gerade im Vordergrund ist (für *Nur-im-Vordergrund*-Regeln und Kamera-/Mikrofon-Warnungen).
- **`CAMERA` (optional):** Wird lokal nur zum Scannen von WireGuard-QR-Codes oder zur Kamera-Statusprüfung genutzt. Es werden keine Bilder oder Videos gespeichert oder übertragen.
- **`POST_NOTIFICATIONS`:** Zeigt lokale Firewall-, Tracker-, Sensor- und optionale Update-Benachrichtigungen an.
- **`REQUEST_INSTALL_PACKAGES` (nur GitHub-Edition, optional):** Ausschließlich für die Installation einer von dir bestätigten, kryptografisch geprüften Sentinel-APK von GitHub Releases. In der Google-Play-Edition ist diese Berechtigung nicht enthalten.
- **`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`:** Erkennt Netzwerkwechsel und prüft lokal die WLAN-DNS-Integrität.
- **`ACCESS_LOCAL_NETWORK` (ab Android 17, optional):** Wird ausschließlich genutzt, um Datenverkehr deiner erlaubten Apps über das Full-Tunnel-VPN an Geräte im lokalen WLAN (z. B. Router, Drucker oder NAS) weiterzuleiten. Sentinel führt keine lokalen Netzwerk-Scans durch, erstellt kein Geräte-Fingerprinting und überträgt keinerlei lokale Netzwerkdaten an Dritte.
- **`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`:** Hält die lokale Firewall im Hintergrund und nach Neustarts zuverlässig aktiv.

## 6. Deine Rechte nach der DSGVO

Da Sentinel keine personenbezogenen Daten auf externen Servern speichert, liegen uns keine Daten über dich vor, die remote eingesehen oder gelöscht werden müssten. Du hast jederzeit die volle Kontrolle über alle lokalen Daten auf deinem Gerät.

Wenn du uns per E-Mail kontaktierst, verwenden wir deine Nachricht ausschließlich zur Bearbeitung deiner Anfrage und löschen sie nach Erledigung, sofern keine gesetzlichen Aufbewahrungspflichten entgegenstehen. Nach der DSGVO hast du das Recht auf Auskunft, Berichtigung, Löschung, Einschränkung der Verarbeitung sowie das Recht auf Beschwerde bei einer Datenschutz-Aufsichtsbehörde.

## 7. Änderungen dieser Datenschutzerklärung

Bei funktionalen Änderungen an Sentinel können wir diese Datenschutzerklärung anpassen. Die jeweils aktuelle Fassung findest du immer in diesem Repository unter `PRIVACY.de.md`.
