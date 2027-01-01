[English](README.md) | **Français** | [Español](README.es.md) | [Deutsch](README.de.md)

# Lumen Health

![Version v1.4.3](https://img.shields.io/badge/Version-v1.4.3-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**Un tableau de bord bien-être Android privé qui transforme vos données Health Connect en tendances quotidiennes claires — sans compte ni pistage développeur.**

Développé en Kotlin et Jetpack Compose, Lumen Health lit vos données Health Connect en lecture seule, conserve tout localement dans une base SQLCipher AES-256 protégée par l'Android Keystore et détaille chaque calcul en toute transparence.

---

## Captures d'écran (Mode démo)

| Accueil · Pas & FC | Accueil · SpO₂, Eau & Score | Santé · Charge & Activité | Santé · Sommeil & Cardio | Analyses IA |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/fr/1.png" width="180" alt="Écran Accueil affichant les pas et la fréquence cardiaque en mode démo" /> | <img src="docs/screenshots/fr/2.png" width="180" alt="Écran Accueil affichant SpO2, Score du jour, Eau et Nutrition" /> | <img src="docs/screenshots/fr/3.png" width="180" alt="Écran Santé affichant la Charge quotidienne 0-100 et les anneaux d'activité" /> | <img src="docs/screenshots/fr/4.png" width="180" alt="Écran Santé affichant sommeil, FC repos, tension, besoin de sommeil et points cardio" /> | <img src="docs/screenshots/fr/5.png" width="180" alt="Feuille Analyses bien-être IA en mode règles locales" /> |

---

## Télécharger la dernière version

- **GitHub Releases (APK signé) :** Téléchargez la **`v1.4.3`** (`com.lumenhealth.app`) depuis **[GitHub Releases](https://github.com/OsamaZouilig/lumen-health/releases/latest)**.
- **Mises à jour automatiques via Obtainium :** Ajoutez `https://github.com/OsamaZouilig/lumen-health` dans **[Obtainium](https://github.com/ImranR98/Obtainium)** pour récupérer directement l'APK `githubRelease` signé (`com.lumenhealth.app`) sans magasin tiers intermédiaire.
- **F-Droid :** Merge Request de soumission ouverte — **[fdroid/fdroiddata!65285](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/65285)**.
- **Google Play Store :** Prévu (variante `play` prête).

> **Installation et vérification :** Autorisez *Installer des applis inconnues* pour votre navigateur ou Obtainium, puis vérifiez l'empreinte SHA-256 de l'APK indiquée dans les notes de version GitHub avant l'installation.

> **Variantes de release et migration d'identifiant**
> - **APK GitHub / F-Droid (`githubRelease`) :** Inclut les permissions Health Connect étendues (`READ_OXYGEN_SATURATION`, `READ_BLOOD_PRESSURE`) et la prise en charge d'Ollama en loopback (`localhost` / `127.0.0.1`).
> - **AAB Google Play (`playRelease`, prévu) :** Strictement HTTPS-only avec des permissions Health Connect réduites pour respecter les règles du Play Store.
> - **Migration depuis `com.pulsevault.app` (`<= v1.4.1`) :** Android considère `com.lumenhealth.app` comme une nouvelle application. Exportez une sauvegarde chiffrée (**Confidentialité → ZIP chiffré**) avant de changer, puis restaurez-la dans la nouvelle application (**Confidentialité → Restaurer ZIP**).

---

## Transparence IA et avertissement

> **Application de bien-être général — ni un dispositif médical certifié ni évalué.** Selon notre propre évaluation, Lumen Health est destinée exclusivement au bien-être général et à l'information personnelle. Elle n'est pas un dispositif médical certifié, homologué ni évalué, ne vise pas à diagnostiquer, traiter, guérir ou prévenir une quelconque affection et ne remplace jamais l'avis d'un professionnel de santé qualifié. Consultez [DISCLAIMER.md](DISCLAIMER.md) (la version française prévaut en France conformément à la *Loi Toubon*).

- **Assistant IA intégré (optionnel, désactivé par défaut) :**
  - Le mode par défaut est **Hors ligne (règles locales)** et n'effectue **aucune** requête réseau.
  - Si vous activez explicitement **BYOK Cloud** ou **Ollama local (loopback)**, l'assistant est clairement identifié comme une **IA automatisée — ni un humain ni un médecin** (Règlement européen sur l'IA, Art. 50).
  - HTTP en clair est pris en charge uniquement sur **loopback** (`localhost` / `127.0.0.1`, ex. serveur sur l'appareil ou `adb reverse tcp:11434 tcp:11434`) dans la variante `github`. Les serveurs distants exigent HTTPS. La variante `play` est strictement HTTPS-only sans aucune exception en clair.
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
- **FC au repos dérivée (P10) et références glissantes sur 14 jours :** Estime la FC au repos via le 10e percentile inférieur des mesures valides pendant le sommeil (≥20 mesures) en l'absence de valeur rapportée. Inclut la calibration initiale (`Calibration X/3`), des fiches transparentes « Comment est-ce calculé ? » et un score de **Charge quotidienne (0–100)** indépendant du taux d'échantillonnage.
- **Indicateurs de bien-être :** **Besoin de sommeil / Dette** dynamique, **Points cardio hebdo** (glissant sur 7 jours) et **Journal d'habitudes** chiffré.
- **Hydratation et Nutrition :** Suivi local de l'eau, journal alimentaire et calculateur déterministe **Mifflin-St Jeor (MB/TDEE et macros)** doté de seuils de sécurité non cliniques (`max(MB, 1 200 / 1 500 kcal)` et déficit maximal de 25 %) ainsi que d'une option **Masquer les objectifs calories et poids**.
- **Widgets Jetpack Glance :** Trois widgets au thème Lavande (**Récupération**, **Hydratation rapide** et **Résumé du jour**) respectant le verrouillage de l'application, traduits et fournis avec des aperçus XML et images statiques.
- **Localisation instantanée :** Changement immédiat sans redémarrage entre **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)** et **Deutsch (`DE`)**.
- **Sauvegarde ZIP chiffrée, export et suppression :** Export/restauration d'archives **`.zip` AES-256** protégées par mot de passe (plus JSON/CSV non chiffrés avec avertissement explicite), mode **Démo** en mémoire et effacement complet en un geste des tables Room, journaux locaux et clés IA/DB.

---

## Architecture

```mermaid
flowchart LR
    HC["Health Connect\n(lecture seule)"] --> REPO["Repository & logique métier\n(calcul déterministe)"]
    REPO --> DB["Room + SQLCipher chiffré\n(AES-256 / Android Keystore)"]
    DB --> UI["Interface Jetpack Compose"]
    DB --> W["Widgets Glance"]
    DB --> AI["Ollama local ou IA BYOK\n(optionnels)"]
```

---

## Vérification et tests (`v1.4.3`)

- **Tests unitaires :** `85/85` réussis (`22` suites, `0` échec, `0` erreur, `0` ignoré) via `./gradlew testGithubDebugUnitTest`.
- **Signature release vérifiée :** L'APK `githubRelease` et l'AAB `playRelease` sont optimisés par R8, signés et vérifiés avec `apksigner verify --print-certs` et `jarsigner -verify`.
- **Alignement 16 Ko (ELF) :** Vérifié via `zipalign -c -P 16 -v 4` (compatible Android 15+).
- **Métadonnées F-Droid propres :** `dependenciesInfo` Gradle est désactivé (`includeInApk = false`, `includeInBundle = false`), donnant `0` entrée de métadonnées de dépendances dans l'APK et l'AAB.

---

## Limites connues

- **Stockage strictement local :** Aucune synchronisation cloud automatique. Les sauvegardes et migrations d'appareil reposent sur l'export/restauration manuel en **`.zip` AES-256** protégé par mot de passe.
- **Dépend de Health Connect :** La lecture biométrique nécessite la plateforme Health Connect d'Android et une source de données connectée.
- **Calibration initiale :** Les références glissantes sur 14 jours et estimations de récupération nécessitent au moins 3 jours de données synchronisées (`Calibration X/3`) pour se stabiliser (démarrage à froid).
- **Estimations de bien-être général uniquement :** Les scores et objectifs sont purement informatifs — ce n'est ni un dispositif médical certifié ni évalué.
- **L'IA cloud BYOK optionnelle n'est pas anonyme :** Les fournisseurs externes reçoivent des données minimisées accompagnées de votre clé API et de votre adresse IP. Privilégiez le mode **Règles locales** ou **Ollama en loopback** pour zéro transmission externe.

---

## Compiler depuis les sources

### Prérequis
- JDK 17+ (ou le JBR fourni avec Android Studio)
- Android SDK avec la plateforme API 37 et Build Tools `36.0.0`

### Tests unitaires et compilation des livrables Release

**macOS / Linux :**
```bash
./gradlew testGithubDebugUnitTest assembleGithubRelease bundlePlayRelease
```

**Windows (PowerShell) :**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat testGithubDebugUnitTest assembleGithubRelease bundlePlayRelease
```

### Installation sur appareil physique
```bash
adb install -r "app/build/outputs/apk/github/release/app-github-release.apk"
```

### Signature Release
La signature release lit les identifiants depuis un fichier `keystore.properties` non suivi ou via les variables d'environnement (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). En leur absence, `assembleGithubRelease` / `bundlePlayRelease` produisent des artefacts non signés optimisés par R8.

---

## Documentation et mentions légales

- [LICENSE](LICENSE) — Licence MIT (code source uniquement)
- [NOTICE](NOTICE) — Mentions tierces (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) et notice de marque
- [DISCLAIMER.md](DISCLAIMER.md) — Avertissements bien-être non médicaux (EN / FR, *Loi Toubon*) et clause de sauvegarde européenne
- [PRIVACY.md](PRIVACY.md) — Politique de confidentialité locale, engagement Limited Use Health Connect et transparence BYOK (EN / FR) · HTML statique : [docs/privacy.html](docs/privacy.html)
- [SECURITY.md](SECURITY.md) — Modèle de menace, versions prises en charge, signalement privé des vulnérabilités et note CRA
- [CONTRIBUTING.md](CONTRIBUTING.md) — Guide de contribution, conventions et soumissions interdites

---

## Crédits

- **Inspiration UI :** Concept original Lavender Home/Health par **`@uiux.adom`** sur Instagram — réimplémenté de façon indépendante en Jetpack Compose.
- **Bibliothèques principales :** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance et AndroidX Biometric.
