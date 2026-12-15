<div align="center">

<img src="docs/icon.svg" width="96" alt="Icône Reelease">

# Reelease

**Blocage des Reels, Shorts et vidéos courtes pour Android™, sans quitter les apps.**

Instagram, YouTube, TikTok, Snapchat et Facebook restent utilisables : seul le défilement sans fin disparaît. Sans compte, sans publicité : les données restent sur l'appareil.

[![Version](https://img.shields.io/github/v/release/zoltex999/reelease?label=version&color=F0849F)](https://github.com/zoltex999/reelease/releases)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white)
![Hors ligne](https://img.shields.io/badge/hors%20ligne-100%25-black)
[![Licence](https://img.shields.io/badge/licence-PolyForm%20NC-lightgrey)](LICENSE.md)

<br>
<a href="https://github.com/zoltex999/reelease/releases/latest/download/Reelease.apk"><img src="docs/install.svg" width="350" alt="Installer Reelease"></a>
<br>

<img src="docs/store/strip.png" width="100%" alt="Une pelote de fil qui devient une fleur, une seule tuile vidéo ouverte parmi des tuiles fermées, et des colonnes de points qui diminuent du lundi au dimanche">

</div>

---

## Fonctionnalités

<table>
<tr><td width="56" align="center"><img src="docs/icons/shield.svg" width="32" alt=""></td><td><b>Blocage ciblé</b><br>Reels, Shorts, Spotlight et fil TikTok sont bloqués. Messages, stories des amis et vidéos longues restent accessibles.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/block.svg" width="32" alt=""></td><td><b>Écran de blocage</b><br>Un écran calme remplace la vidéo, avec la série en cours et une phrase tirée au hasard, puis retour à l'écran précédent.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/message.svg" width="32" alt=""></td><td><b>Vidéo reçue d'un ami</b><br>Un Reel reçu en message ou un Short ouvert depuis un lien se regarde seul. Le suivant est bloqué.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/search.svg" width="32" alt=""></td><td><b>Short choisi</b><br>Sur YouTube, un Short trouvé par la recherche, dans l'historique ou dans les notifications s'ouvre, jusqu'à 5 de suite. Le swipe reste bloqué.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/pause.svg" width="32" alt=""></td><td><b>Pause réfléchie</b><br>Une raison à écrire, une durée à choisir, puis un appui de 5 secondes pour mettre la protection en pause.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/stats.svg" width="32" alt=""></td><td><b>Statistiques</b><br>Série, temps gagné, tentatives de la semaine, et répartition par heure et par app sur 30 jours.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/bell.svg" width="32" alt=""></td><td><b>Alertes</b><br>Une notification signale que le service est coupé ou qu'une app a changé après une mise à jour.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/widget.svg" width="32" alt=""></td><td><b>Widgets</b><br>Quatre widgets d'écran d'accueil : série, temps gagné, résumé et semaine.</td></tr>
<tr><td width="56" align="center"><img src="docs/icons/globe.svg" width="32" alt=""></td><td><b>Langues</b><br>Français, anglais et allemand, choisis au premier lancement puis dans les réglages.</td></tr>
</table>

Les règles sont vérifiées sur Instagram, YouTube et Snapchat, sauf trois cas Snapchat encore à tester : un Spotlight reçu dans un chat, une story ouverte depuis la carte et la story d'un ami. Celles de TikTok et de Facebook n'ont pas encore été testées sur un téléphone.

## Confidentialité

<img src="docs/icons/lock.svg" width="32" alt="" align="left">

Aucun compte, aucune publicité, aucune télémétrie et aucune permission Internet. Le service d'accessibilité repère les écrans à partir d'identifiants, de libellés et de positions ; il n'enregistre jamais le contenu des messages. Permissions demandées : accessibilité, notifications, alarmes exactes, démarrage du téléphone et empreinte digitale. Les bibliothèques Android ajoutent l'état du réseau et le travail en arrière-plan, sans accès à Internet.

## Installation

1. Télécharger `Reelease.apk` depuis la [dernière release](https://github.com/zoltex999/reelease/releases/latest) sur le téléphone (Android 11 ou plus récent).
2. Ouvrir le fichier et autoriser l'installation quand Android le demande.
3. Choisir la langue et les apps, puis activer Reelease dans Paramètres > Accessibilité > Applications installées.

Si l'interrupteur est grisé, ouvrir Paramètres > Applications > Reelease, puis ⋮ > Autoriser les paramètres restreints. Sur Samsung, régler aussi la batterie de Reelease sur « Non restreinte », sinon le système peut couper le service.

Une nouvelle version s'installe par-dessus la précédente sans perte de données. L'app ne se met jamais à jour automatiquement.

## Compilation

Prérequis : JDK 17 ou supérieur et SDK Android 37.2.

```powershell
.\gradlew.bat assembleDebug
```

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Avec `-PsampleData=true`, le build debug affiche des données d'exemple.

Pour un APK release, copier `keystore.properties.example` en `keystore.properties` (ignoré par git) et y renseigner la clé de signature. Sans ce fichier, `assembleRelease` refuse de signer. Conserver la même clé et incrémenter `versionCode` permet d'installer les mises à jour sans perte de données.

## Stack technique

Kotlin, Jetpack Compose, AccessibilityService, Room, DataStore, Glance, AlarmManager.

## Licences

Code source sous [PolyForm Noncommercial 1.0.0](LICENSE.md) : utilisation, modification et redistribution libres, à l'exclusion de tout usage commercial. Copyright Zoltex.

Polices [Lora](app/src/main/assets/licenses/OFL-lora.txt) et [Manrope](app/src/main/assets/licenses/OFL-manrope.txt) sous SIL Open Font License 1.1. Icônes [Lucide](app/src/main/assets/licenses/ISC-lucide.txt) sous licence ISC et logos [Simple Icons](app/src/main/assets/licenses/CC0-simple-icons.txt) sous CC0 1.0.

Instagram, YouTube, TikTok, Snapchat et Facebook sont des marques de leurs propriétaires respectifs, sans lien avec ce projet.

Android est une marque de Google LLC. Le robot Android est reproduit ou modifié à partir d'une ressource créée et partagée par Google, utilisée selon les conditions de la licence [Creative Commons Attribution 3.0](https://creativecommons.org/licenses/by/3.0/).
