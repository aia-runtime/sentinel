# Política de Privacidad — Sentinel para Android

**Idiomas:** [English](PRIVACY.md) | [Deutsch](PRIVACY.de.md) | **Español** | [Français](PRIVACY.fr.md)

*Última actualización: diciembre de 2026*

## 1. Responsable del tratamiento

**alkhemeia.de**  
Correo electrónico: [alkhemeia.de@gmail.com](mailto:alkhemeia.de@gmail.com)

## 2. Principio fundamental: 100 % local (Offline-First)

Sentinel para Android está diseñada como una **aplicación de cortafuegos y protección de red estrictamente local**.

- **Sin servidor propio:** Sentinel no opera ningún servidor central.
- **Sin cuentas de usuario:** No se requiere registro ni inicio de sesión.
- **Sin seguimiento, analítica ni publicidad:** Sentinel no incluye SDKs publicitarios, reportes automáticos de fallos ni envíos de telemetría.
- **Sin cesión de datos:** Nunca recopilamos, almacenamos ni procesamos tus datos personales en servidores externos.

## 3. Datos almacenados localmente en tu dispositivo

Todos los datos operativos permanecen exclusivamente en el almacenamiento privado de la aplicación en tu dispositivo Android y nunca salen de él:

- Reglas de cortafuegos por aplicación (*Permitir*, *Bloquear*, *Solo en primer plano*) y políticas predeterminadas
- Registros locales de conexiones y bloqueos DNS (rotados automáticamente en el dispositivo)
- Listas locales de filtrado DNS (edición GitHub: listas incluidas, así como listas personalizadas y excepciones)
- Historial local del monitor de sensores (alertas de cámara/micrófono, si está activado)
- Preferencias de la aplicación (idioma, pantalla, canal de actualizaciones)

Puedes eliminar todos los datos locales en cualquier momento desde **Ajustes → Sistema → Borrar todos los datos**, o desinstalando la aplicación.

## 4. Conexiones externas opcionales iniciadas por el usuario

Por defecto, Sentinel no realiza **ninguna conexión en segundo plano**. Solo se contactan servicios externos cuando tú inicias una acción o activas explícitamente una función opcional:

1. **GitHub (`github.com`, `raw.githubusercontent.com`, `release-assets.githubusercontent.com`):**
   - Al abrir esta política de privacidad en la app, o (solo edición GitHub) al buscar actualizaciones manualmente, activar la comprobación automática opcional o actualizar manualmente las listas de filtros estándar.
   - Por motivos técnicos, tu dirección IP y encabezados HTTPS estándar se envían a GitHub, Inc. Consulta la [Declaración de privacidad de GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
2. **DNS cifrado (DNS-over-HTTPS / DoH):**
   - Si configuras un servidor DoH (p. ej. Cloudflare, Quad9 o uno propio), las consultas DNS se envían directamente a dicho proveedor.
3. **Red Tor (plugin Tor):**
   - Si activas el plugin opcional de Tor, el tráfico de las aplicaciones seleccionadas se enruta a través de la red pública Tor.
4. **WireGuard VPN (plugin WireGuard):**
   - Si importas tu propia configuración WireGuard, el tráfico se dirige exclusivamente al servidor WireGuard que hayas configurado.
5. **URLs personalizadas de listas de filtros (DNS Shield, edición GitHub):**
   - Si añades URLs HTTPS de terceros, Sentinel descarga las listas directamente desde los servidores indicados por ti.
6. **Apoyo voluntario al proyecto (edición Google Play):**
   - Las contribuciones voluntarias en la edición Google Play se procesan exclusivamente a través de Google Play Billing. Sentinel no recibe ningún dato de pago.

## 5. Permisos de Android

Sentinel solicita únicamente los permisos necesarios para sus funciones locales de seguridad:

- **`BIND_VPN_SERVICE` (Android VpnService):** Crea un túnel VPN local en el dispositivo para aplicar reglas de cortafuegos y filtrado DNS sin acceso root. El tráfico no pasa por ningún servidor de Sentinel.
- **`QUERY_ALL_PACKAGES`:** Muestra las aplicaciones instaladas para configurar reglas individuales y atribuir conexiones. Esta lista nunca sale de tu dispositivo.
- **`PACKAGE_USAGE_STATS` (opcional):** Detecta localmente la aplicación activa en primer plano (para reglas *Solo en primer plano* y alertas de cámara/micrófono).
- **`CAMERA` (opcional):** Se usa localmente solo para escanear códigos QR de WireGuard o supervisar el acceso a la cámara. No se graban ni transmiten imágenes ni vídeos.
- **`POST_NOTIFICATIONS`:** Muestra notificaciones locales de cortafuegos, rastreadores, sensores y actualizaciones opcionales.
- **`REQUEST_INSTALL_PACKAGES` (solo edición GitHub, opcional):** Solo para instalar actualizaciones APK verificadas de Sentinel descargadas desde GitHub Releases tras tu confirmación. No se solicita en la edición Google Play.
- **`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`:** Detecta cambios de red y verifica localmente la integridad DNS del Wi-Fi.
- **`ACCESS_LOCAL_NETWORK` (Android 17+, opcional):** Se utiliza únicamente para reenviar el tráfico de tus aplicaciones permitidas a dispositivos de tu red Wi-Fi local (como routers, impresoras o sistemas NAS) a través de la VPN de túnel completo. Sentinel no realiza escaneos de red local ni huellas digitales de dispositivos y nunca transmite datos de la red local a terceros.
- **`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`:** Mantiene el cortafuegos local activo en segundo plano y tras reiniciar el dispositivo.

## 6. Tus derechos según el RGPD

Dado que Sentinel no recopila ni almacena datos personales en servidores externos, no disponemos de datos personales tuyos. Tienes el control total sobre los datos locales en tu dispositivo.

Si nos escribes por correo electrónico, utilizaremos tu mensaje únicamente para responder a tu consulta y lo eliminaremos una vez resuelta, salvo obligación legal de conservación. Conforme al RGPD, tienes derecho de acceso, rectificación, supresión, limitación del tratamiento y a presentar una reclamación ante una autoridad de control de protección de datos.

## 7. Cambios en esta Política de Privacidad

Podemos actualizar esta Política de Privacidad si cambian las funciones de Sentinel. La versión vigente siempre está publicada en este repositorio en `PRIVACY.es.md`.
