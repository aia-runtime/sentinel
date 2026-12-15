# Politique de confidentialité — Sentinel pour Android

**Langues :** [English](PRIVACY.md) | [Deutsch](PRIVACY.de.md) | [Español](PRIVACY.es.md) | **Français**

*Dernière mise à jour : décembre 2026*

## 1. Responsable du traitement

**alkhemeia.de**  
E-mail : [alkhemeia.de@gmail.com](mailto:alkhemeia.de@gmail.com)

## 2. Principe fondamental : 100 % local (Offline-First)

Sentinel pour Android est conçue comme une **application de pare-feu et de protection réseau strictement locale**.

- **Aucun serveur propriétaire :** Sentinel n'exploite aucun serveur central.
- **Aucun compte utilisateur :** Aucune inscription ni connexion n'est requise.
- **Aucun suivi, aucune analyse, aucune publicité :** Sentinel ne contient aucun SDK publicitaire, aucun envoi de rapport de plantage et aucune télémétrie.
- **Aucun partage de données :** Nous ne collectons, ne stockons et ne traitons aucune donnée personnelle sur des serveurs externes.

## 3. Données stockées localement sur votre appareil

Toutes les données de fonctionnement restent exclusivement dans le stockage privé de l'application sur votre appareil Android et ne le quittent jamais :

- Règles de pare-feu par application (*Autoriser*, *Bloquer*, *Premier plan uniquement*) et règles par défaut
- Journaux locaux de connexions et de blocages DNS (rotation automatique locale)
- Listes locales de filtrage DNS (édition GitHub : listes intégrées ainsi que vos listes personnalisées et exceptions)
- Historique local du moniteur de capteurs (alertes caméra/microphone, si activé)
- Préférences de l'application (langue, affichage, canal de mise à jour)

Vous pouvez supprimer toutes les données locales à tout moment dans **Paramètres → Système → Effacer toutes les données**, ou en désinstallant l'application.

## 4. Connexions externes facultatives déclenchées par l'utilisateur

Par défaut, Sentinel n'établit **aucune connexion en arrière-plan**. Des services externes ne sont contactés que lorsque vous déclenchez manuellement une action ou activez explicitement une fonctionnalité facultative :

1. **GitHub (`github.com`, `raw.githubusercontent.com`, `release-assets.githubusercontent.com`) :**
   - Lors de l'ouverture de cette politique de confidentialité dans l'application, ou (édition GitHub uniquement) lorsque vous recherchez manuellement des mises à jour, activez la vérification automatique facultative ou mettez à jour manuellement les listes de filtres standard.
   - Pour des raisons techniques, votre adresse IP et les en-têtes HTTPS standard sont transmis à GitHub, Inc. Voir la [Déclaration de confidentialité de GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).
2. **DNS chiffré (DNS-over-HTTPS / DoH) :**
   - Si vous configurez un résolveur DoH (par ex. Cloudflare, Quad9 ou votre propre serveur), vos requêtes DNS lui sont envoyées directement.
3. **Réseau Tor (plugin Tor) :**
   - Si vous activez le plugin Tor facultatif, le trafic des applications sélectionnées transite par le réseau public Tor.
4. **VPN WireGuard (plugin WireGuard) :**
   - Si vous importez votre propre configuration WireGuard, le trafic est acheminé exclusivement vers le serveur WireGuard que vous avez configuré.
5. **URLs de listes personnalisées (DNS Shield, édition GitHub) :**
   - Si vous ajoutez des URLs HTTPS tierces, Sentinel télécharge ces listes directement depuis les serveurs que vous avez indiqués.
6. **Soutien volontaire au projet (édition Google Play) :**
   - Les contributions volontaires dans l'édition Google Play sont traitées exclusivement par Google Play Billing. Sentinel ne reçoit aucune donnée de paiement.

## 5. Autorisations Android

Sentinel demande uniquement les autorisations nécessaires à ses fonctions locales de sécurité :

- **`BIND_VPN_SERVICE` (Android VpnService) :** Crée un tunnel VPN local sur l'appareil pour appliquer les règles de pare-feu et le filtrage DNS sans accès root. Aucun trafic n'est acheminé vers un serveur Sentinel.
- **`QUERY_ALL_PACKAGES` :** Liste les applications installées afin de définir des règles par application et d'attribuer les connexions. Cette liste ne quitte jamais votre appareil.
- **`PACKAGE_USAGE_STATS` (facultatif) :** Détecte localement l'application au premier plan (pour les règles *Premier plan uniquement* et les alertes caméra/microphone).
- **`CAMERA` (facultatif) :** Utilisée localement uniquement pour scanner des QR codes WireGuard ou surveiller l'accès caméra. Aucune photo ni vidéo n'est enregistrée ou transmise.
- **`POST_NOTIFICATIONS` :** Affiche les notifications locales du pare-feu, des traceurs, des capteurs et des mises à jour facultatives.
- **`REQUEST_INSTALL_PACKAGES` (édition GitHub uniquement, facultatif) :** Uniquement pour installer une mise à jour APK Sentinel vérifiée depuis GitHub Releases après votre confirmation. Non demandée dans l'édition Google Play.
- **`ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` :** Détecte les changements de réseau et vérifie localement l'intégrité DNS du Wi-Fi.
- **`ACCESS_LOCAL_NETWORK` (Android 17+, facultatif) :** Utilisée uniquement pour acheminer le trafic de vos applications autorisées vers les appareils de votre réseau Wi-Fi local (routeurs, imprimantes ou NAS) via le VPN en tunnel complet. Sentinel n'effectue aucun scan du réseau local, aucune prise d'empreinte d'appareil et ne transmet jamais de données réseau locales à des tiers.
- **`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` :** Maintient le pare-feu local actif en arrière-plan et après un redémarrage.

## 6. Vos droits selon le RGPD

Sentinel ne collectant et ne stockant aucune donnée personnelle sur des serveurs externes, nous ne détenons aucune donnée personnelle vous concernant. Vous gardez à tout moment le contrôle total sur vos données locales.

Si vous nous contactez par e-mail, votre message est utilisé uniquement pour répondre à votre demande puis supprimé, sauf obligation légale de conservation. Conformément au RGPD, vous disposez des droits d'accès, de rectification, d'effacement, de limitation du traitement et du droit d'introduire une réclamation auprès d'une autorité de contrôle.

## 7. Modifications de cette politique de confidentialité

Nous pouvons mettre à jour cette politique de confidentialité en cas d'évolution des fonctionnalités de Sentinel. La version la plus récente est toujours publiée dans ce dépôt sous `PRIVACY.fr.md`.
