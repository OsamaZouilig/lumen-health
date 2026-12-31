[English](README.md) | **Français** | [Español](README.es.md) | [Deutsch](README.de.md)

# Lumen Health

![Version 1.3.0](https://img.shields.io/badge/Version-1.3.0-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**Lumen Health** est un tableau de bord de bien-être Android **local-first**, sans télémétrie et chiffré, développé en Kotlin et Jetpack Compose. Il lit vos données quotidiennes depuis Health Connect, stocke tout localement dans une base SQLCipher AES-256 protégée par l'Android Keystore et affiche des tendances claires et explicables sans serveur développeur ni pistage.

---

## Transparence IA et avertissement

> **Pas un dispositif médical.** Lumen Health est destinée exclusivement au bien-être général et à l'information personnelle (Règlement UE MDR considérant 19 / FDA General Wellness Category 1). Elle ne vise pas à diagnostiquer, traiter, guérir ou prévenir une quelconque affection et ne remplace jamais l'avis d'un professionnel de santé qualifié. Consultez [DISCLAIMER.md](DISCLAIMER.md) (la version française prévaut en France conformément à la *Loi Toubon*).

- **Assistant IA intégré (optionnel, désactivé par défaut) :**
  - Le mode par défaut est **Hors ligne (règles locales)** et n'effectue **aucune** requête réseau.
  - Si vous activez explicitement **BYOK Cloud** ou **Ollama LAN**, l'assistant est clairement identifié comme une **IA automatisée — ni un humain ni un médecin** (Règlement européen sur l'IA, Art. 50).
  - Les résumés sortants appliquent une **suppression des identifiants directs / minimisation des données** (aucun nom, e-mail, date, horodatage brut, GPS ni identifiant Health Connect). **Ce n'est pas une anonymisation juridique** avec une clé API cloud personnelle, car votre clé API et votre adresse IP relient les requêtes à votre compte fournisseur. Les réponses en texte libre contournent ce filtrage et sont transmises directement à l'endpoint configuré.
  - Les réponses générées par IA peuvent être inexactes et ne constituent jamais un avis médical.
- **Développement assisté par IA :**
  - Ce dépôt a été conçu avec l'assistance d'agents de code IA (**Gemini / Antigravity** — ~99 % du code, des tests et de la documentation), puis dirigé, relu, testé sur un appareil Android physique et publié par le mainteneur.

---

## Fonctionnalités principales

- **Synchronisation Health Connect en lecture seule :** Permissions granulaires pour la fréquence cardiaque, la FC au repos, les séances et phases de sommeil, les pas, l'activité, la SpO₂, la tension artérielle et l'hydratation optionnelle (`HydrationRecord`). Gestion propre des permissions partielles.
- **Stockage local chiffré :** **Room + SQLCipher `4.22.0` (AES-256, aligné sur les pages ELF 16 Ko)** avec une phrase secrète aléatoire 256 bits protégée par une clé non exportable **Android Keystore (`AES/GCM/NoPadding`)**.
- **Zéro télémétrie et exclusion des sauvegardes :** Aucun serveur développeur, compte, analytics, Crashlytics ni SDK publicitaire. `android:allowBackup="false"`, `backup_rules.xml` et `data_extraction_rules.xml` excluent `root`, `file`, `database` et `sharedpref` des sauvegardes cloud et du transfert appareil à appareil (Android 12+).
- **Sécurité de l'appareil :** **Verrouillage biométrique / code de l'appareil** optionnel, **blocage des captures d'écran (`FLAG_SECURE`)**, journaux de plantage locaux nettoyés (`filesDir/crashes/`) et attestation locale **18+** sans donnée d'identité au premier lancement.
- **Unités Métrique (SI) / Impérial (US) :** Bascule instantanée (`ml`/`fl oz`, `kg`/`lbs`, `cm`/`ft & in`, `km`/`mi`, `°C`/`°F`) avec persistance strictement en SI dans Room.
- **FC au repos dérivée (P10) et références glissantes sur 14 jours :** Estime la FC au repos via le 10e percentile inférieur des mesures valides pendant le sommeil (≥20 mesures) en l'absence de valeur rapportée. Inclut la calibration initiale (`Calibration X/3`), des fiches transparentes « Comment est-ce calculé ? » et un score de **Charge (0–21)** indépendant du taux d'échantillonnage.
- **Indicateurs de bien-être :** **Besoin de sommeil / Dette** dynamique, **Points cardio hebdo** (glissant sur 7 jours) et **Journal d'habitudes** chiffré.
- **Hydratation et Nutrition :** Suivi local de l'eau, journal alimentaire et calculateur déterministe **Mifflin-St Jeor (MB/TDEE et macros)** doté de seuils de sécurité non cliniques (`max(MB, 1 200 / 1 500 kcal)` et déficit maximal de 25 %) ainsi que d'une option **Masquer les objectifs calories et poids**.
- **Widgets Jetpack Glance :** Trois widgets au thème Lavande (**Récupération**, **Hydratation rapide** et **Résumé du jour**) respectant le verrouillage de l'application, traduits et fournis avec des aperçus XML et images statiques.
- **Localisation instantanée :** Changement immédiat sans redémarrage entre **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)** et **Deutsch (`DE`)**.
- **Export et suppression :** Export local JSON ou CSV via Android Storage Access Framework (SAF), et effacement complet en un geste des tables Room et des clés IA chiffrées.

---

## Captures d'écran

Les captures d'écran seront ajoutées dans `docs/screenshots/` :

| Accueil | Santé | Confidentialité & IA | Widgets Glance |
| :---: | :---: | :---: | :---: |
| ![Accueil](docs/screenshots/home.png) | ![Santé](docs/screenshots/health.png) | ![Confidentialité](docs/screenshots/privacy.png) | ![Widgets](docs/screenshots/widgets.png) |

---

## Compilation et installation

### Prérequis
- JDK 17+ (ou le JBR fourni avec Android Studio)
- Android SDK avec la plateforme API 37 et Build Tools `36.0.0`

### Tests unitaires et compilation de l'APK Debug

**macOS / Linux :**
```bash
./gradlew testUniversalDebugUnitTest assembleUniversalDebug
```

**Windows (PowerShell) :**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat testUniversalDebugUnitTest assembleUniversalDebug
```

### Installation sur appareil physique
```bash
adb install -r "app/build/outputs/apk/universal/debug/app-universal-debug.apk"
```

### Signature Release
La signature release lit les identifiants depuis un fichier `keystore.properties` non suivi ou via les variables d'environnement (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). En leur absence, `assembleUniversalRelease` produit un APK non signé optimisé par R8.

---

## Limite du dépôt (`samsungRaw`)

La lecture brute des capteurs Wear OS (`samsungRaw`) réside dans un **dépôt séparé** afin de maintenir les binaires restreints du SDK Samsung (ex. `samsung-health-sensor-api*.aar`) hors de ce dépôt public sous licence MIT. Ce dépôt inclut uniquement la variante ouverte `universal` basée sur Health Connect.

---

## Documentation et mentions légales

- [LICENSE](LICENSE) — Licence MIT (code source uniquement)
- [NOTICE](NOTICE) — Mentions tierces (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) et notice de marque
- [DISCLAIMER.md](DISCLAIMER.md) — Avertissements bien-être non médicaux (EN / FR, *Loi Toubon*) et clause de sauvegarde européenne
- [PRIVACY.md](PRIVACY.md) — Politique de confidentialité locale, engagement Limited Use Health Connect et transparence BYOK (EN / FR)
- [SECURITY.md](SECURITY.md) — Modèle de menace, versions prises en charge, signalement privé des vulnérabilités et note CRA
- [CONTRIBUTING.md](CONTRIBUTING.md) — Guide de contribution, conventions et soumissions interdites

---

## Crédits

- **Inspiration UI :** Concept original Lavender Home/Health par **`@uiux.adom`** sur Instagram — réimplémenté de façon indépendante en Jetpack Compose.
- **Bibliothèques principales :** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance et AndroidX Biometric.
