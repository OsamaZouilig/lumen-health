**English** | [Français](README.fr.md) | [Español](README.es.md) | [Deutsch](README.de.md)

# Lumen Health

![Version v1.4.3](https://img.shields.io/badge/Version-v1.4.3-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**A private Android wellness dashboard that turns Health Connect data into understandable daily trends — without accounts or developer tracking.**

Built with Kotlin and Jetpack Compose, Lumen Health reads your Health Connect metrics in read-only mode, keeps everything inside an AES-256 SQLCipher database protected by Android Keystore, and explains every score transparently.

---

## Screenshots (Demo Mode)

| Home · Steps & HR | Home · SpO₂, Water & Score | Health · Daily Load & Rings | AI Wellness Insights |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/en/1.png" width="210" alt="Home screen showing steps chart and heart rate waveform in Demo Mode" /> | <img src="docs/screenshots/en/2.png" width="210" alt="Home screen showing SpO2, Daily Score, Water tracker, and Nutrition summary" /> | <img src="docs/screenshots/en/3.png" width="210" alt="Health screen showing Daily Load 0-100 and Body Activity concentric rings" /> | <img src="docs/screenshots/en/4.png" width="210" alt="AI Wellness Insights sheet showing local rule-based summary and disclosures" /> |

---

## Download Latest Release

- **GitHub Releases (Signed APK):** Download **`v1.4.3`** (`com.lumenhealth.app`) from **[GitHub Releases](https://github.com/OsamaZouilig/lumen-health/releases/latest)**.
- **Auto-Update via Obtainium:** Add `https://github.com/OsamaZouilig/lumen-health` in **[Obtainium](https://github.com/ImranR98/Obtainium)** to fetch signed `githubRelease` APKs (`com.lumenhealth.app`) directly from GitHub Releases with zero third-party store intermediary.
- **F-Droid:** Submission Merge Request open — **[fdroid/fdroiddata!65285](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/65285)**.
- **Google Play Store:** Planned (`play` flavor prepared).

> **Install & verify tip:** Enable *Install unknown apps* for your browser or Obtainium, and compare the downloaded APK's SHA-256 checksum against the release notes on GitHub before installing.

> **Release Flavors & Package ID Migration**
> - **GitHub / F-Droid APK (`githubRelease`):** Includes broader Health Connect permissions (`READ_OXYGEN_SATURATION`, `READ_BLOOD_PRESSURE`) and loopback-only Ollama support (`localhost` / `127.0.0.1`).
> - **Google Play AAB (`playRelease`, planned):** Strictly HTTPS-only with reduced Health Connect permissions to comply with Play Store policies.
> - **Upgrading from `com.pulsevault.app` (`<= v1.4.1`):** Android treats `com.lumenhealth.app` as a new app install. Export a password-protected backup (**Privacy → Encrypted ZIP**) inside your old install before switching, then restore it in the new app (**Privacy → Restore ZIP**).

---

## AI Transparency & Disclaimer

> **General wellness app — not a certified or evaluated medical device.** In our assessment, Lumen Health is intended for general wellness and personal informational purposes only. It is not a certified, cleared, or evaluated medical device, is not intended to diagnose, treat, cure, or prevent any medical condition, and never replaces advice from a qualified healthcare professional. See [DISCLAIMER.md](DISCLAIMER.md) for full details.

- **In-App AI Assistant (Optional, Disabled by Default):**
  - The default mode is **Offline Rule-Based**, which makes **zero** network calls.
  - If you explicitly opt into **BYOK Cloud AI** or **Local Ollama (loopback)**, the assistant is clearly labeled as **automated AI — not a human or clinician** (EU AI Act Art. 50).
  - Plain HTTP is supported strictly on **loopback** (`localhost` / `127.0.0.1`, e.g., an on-device server or `adb reverse tcp:11434 tcp:11434`) in the `github` flavor. Remote servers require HTTPS. The `play` flavor is strictly HTTPS-only with zero cleartext exceptions.
  - Outgoing summary prompts use **direct-identifier stripping / data minimization** (no names, emails, dates, raw timestamps, GPS, or Health Connect IDs). **This is not legal anonymization** when using a personal cloud API key, because your API key and IP address link requests to your provider account. Free-text follow-ups bypass stripping and are sent directly to your configured endpoint.
  - AI outputs may be inaccurate and never constitute medical advice.
- **AI-Assisted Development:**
  - This repository was engineered with AI coding assistance (**Gemini / Antigravity** — ~99% of code, tests, and documentation), and directed, reviewed, tested on real Android hardware, and shipped by the maintainer.

---

## Key Features

- **Read-Only Health Connect Sync:** Granular permissions for heart rate, resting heart rate, sleep sessions & stages, steps, exercise sessions, SpO₂, blood pressure, and optional hydration (`HydrationRecord`). Partial permissions degrade gracefully.
- **Encrypted Local Storage:** **Room + SQLCipher `4.22.0` (AES-256, 16 KB ELF page-size aligned)** using a random 256-bit passphrase wrapped by a non-exportable **Android Keystore (`AES/GCM/NoPadding`)** key.
- **Zero Telemetry & Backup Exclusion:** No developer servers, accounts, analytics, Crashlytics, or ad SDKs. `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` exclude `root`, `file`, `database`, and `sharedpref` from both cloud backup and Android 12+ device-to-device transfer.
- **Device & Screen Security:** Optional **Biometric / Device Credential App Lock**, **Block Screenshots (`FLAG_SECURE`)**, sanitized local crash logs (`filesDir/crashes/`), and zero-PII local **18+ adult attestation** on first launch.
- **Metric (SI) / Imperial (US) Units:** Instant unit toggle (`ml`/`fl oz`, `kg`/`lbs`, `cm`/`ft & in`, `km`/`mi`, `°C`/`°F`) with strict SI-only persistence in Room.
- **Derived Resting HR (P10) & 14-Day Rolling Baselines:** Estimates resting HR from the lowest 10th percentile of valid raw sleep HR samples (≥20 samples) when a reported value is absent. Includes cold-start calibration (`Calibrating X/3`), transparent `"How is this calculated?"` sheets, and a sampling-rate-invariant **Daily Load (0–100)** formula.
- **Wellness Intelligence:** Deterministic **Dynamic Sleep Need / Sleep Debt**, 7-day rolling **Weekly Cardio Points**, and an encrypted daily **Behavior Journal**.
- **Water & Nutrition Logging:** Local hydration tracking plus meal logging and a deterministic **Mifflin-St Jeor BMR/TDEE & macro calculator** featuring non-clinical safety floors (`max(BMR, 1,200 / 1,500 kcal)` and max 25% deficit) and an optional **Hide calorie & weight targets** toggle.
- **Jetpack Glance Home-Screen Widgets:** Three Lavender-themed widgets (**Recovery Snapshot**, **Water Quick-Add**, and **Daily Summary**) with App Lock privacy gating, localized text, XML preview layouts, and static launcher preview images.
- **Instant Localization:** Zero-restart switching across **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)**, and **Deutsch (`DE`)**.
- **Data Portability, Encrypted ZIP Backup & Demo Mode:** Export/restore standard password-protected **AES-256 `.zip` backups** (plus unencrypted JSON/CSV with an explicit warning), wipe all local data/keys/crash logs in one tap, or toggle in-memory **Demo Mode** for clean screenshots. Includes local **AI response reporting** (sanitized preview, never auto-sent).

---

## Architecture

```mermaid
flowchart LR
    HC["Health Connect\n(read-only)"] --> REPO["Repository & Domain Logic\n(deterministic scoring)"]
    REPO --> DB["Encrypted Room + SQLCipher\n(AES-256 / Android Keystore)"]
    DB --> UI["Jetpack Compose UI"]
    DB --> W["Glance Widgets"]
    DB --> AI["Optional Local Ollama\nor BYOK Cloud AI"]
```

---

## Verification & Testing (`v1.4.3`)

- **Unit tests:** `85/85` passing (`22` suites, `0` failures, `0` errors, `0` skipped) via `./gradlew testGithubDebugUnitTest`.
- **Signed release verification:** Both the `githubRelease` APK and `playRelease` AAB are R8-minified, signed, and verified with `apksigner verify --print-certs` and `jarsigner -verify`.
- **16 KB ELF page alignment:** Verified with `zipalign -c -P 16 -v 4` (Android 15+ compliant).
- **F-Droid clean metadata:** Gradle `dependenciesInfo` is disabled (`includeInApk = false`, `includeInBundle = false`), producing `0` dependency-metadata entries in both APK and AAB.

---

## Known Limitations

- **Local-only storage:** There is no automatic cloud sync. Backups and transfers between devices rely on manual password-protected **AES-256 `.zip`** export and restore.
- **Requires Health Connect:** Biometric reads depend on Android's Health Connect platform and compatible connected fitness apps or wearables.
- **Baseline calibration:** Rolling 14-day baselines and recovery estimates need at least 3 days of synced data (`Calibrating X/3`) before stabilizing (cold-start behavior).
- **General wellness estimates only:** Scores and targets are informational wellness estimates — not a certified or evaluated medical device.
- **Optional BYOK Cloud AI is not anonymous:** External cloud AI endpoints receive minimized data along with your personal API key and IP address. Use **Offline Rule-Based** mode or loopback-only **Ollama** for zero external data transmission.

---

## Build from Source

### Prerequisites
- JDK 17+ (or Android Studio's bundled JBR)
- Android SDK with API 37 platform and Build Tools `36.0.0`

### Run Unit Tests & Build Release Artifacts

**macOS / Linux:**
```bash
./gradlew testGithubDebugUnitTest assembleGithubRelease bundlePlayRelease
```

**Windows (PowerShell):**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat testGithubDebugUnitTest assembleGithubRelease bundlePlayRelease
```

### Install on a Physical Device
```bash
adb install -r "app/build/outputs/apk/github/release/app-github-release.apk"
```

### Release Signing
Release signing reads credentials from an untracked `keystore.properties` file or environment variables (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). When absent, `assembleGithubRelease` / `bundlePlayRelease` build R8-shrunk unsigned artifacts cleanly.

---

## Documentation & Legal

- [LICENSE](LICENSE) — MIT License (source code only)
- [NOTICE](NOTICE) — Third-party notices (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) & trademark notice
- [DISCLAIMER.md](DISCLAIMER.md) — Non-medical wellness disclaimers (EN / FR, *Loi Toubon*) & EU civil-law savings clause
- [PRIVACY.md](PRIVACY.md) — Local-first privacy policy, Health Connect Limited Use pledge & BYOK disclosures (EN / FR) · Static HTML: [docs/privacy.html](docs/privacy.html)
- [SECURITY.md](SECURITY.md) — Threat model, supported versions, private vulnerability reporting & CRA notice
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution guidelines, conventions & prohibited submissions

---

## Credits

- **UI Design Inspiration:** Original Lavender Home/Health layout concept by **`@uiux.adom`** on Instagram — reimplemented independently from scratch in Jetpack Compose.
- **Core Libraries:** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance, and AndroidX Biometric.
