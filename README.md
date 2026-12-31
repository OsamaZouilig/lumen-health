# Lumen Health

## 1. AI-Assisted Development Transparency

Approximately **99% of Lumen Health's development** — including architecture iteration, Kotlin/Jetpack Compose UI code, scoring formulas, Room migrations, unit tests, and documentation — was built using AI coding agents, directed, reviewed, tested on a physical Android device, and shipped by a human maintainer.

Every release is verified by automated unit tests, real Health Connect data on hardware, and manual inspection of outgoing permissions and privacy controls before shipping.

---

## 2. Overview & Key Features

**Lumen Health** (`v1.3.0`) is a local-first, privacy-focused Android wellness dashboard built with Kotlin and Jetpack Compose.

- **Local-First Encrypted Storage:** Room database encrypted with **SQLCipher `4.22.0` (AES-256, 16 KB ELF page-size aligned)** using a cryptographically random 256-bit passphrase wrapped by **Android Keystore (`AES/GCM/NoPadding`)**.
- **Zero Telemetry & Cloud/D2D Backup Exclusion:** No analytics, Crashlytics, advertising, or tracking SDKs. `android:allowBackup="false"` is paired with explicit `backup_rules.xml` and `data_extraction_rules.xml` exclusions for `root`, `file`, `database`, and `sharedpref` domains across both cloud backup and device-to-device transfer.
- **Read-Only Health Connect Sync:** Granular read permissions for heart rate, resting heart rate, sleep sessions & stages, steps, exercise sessions, SpO₂, blood pressure, and optional hydration (`HydrationRecord`). Partial permissions degrade gracefully.
- **Metric (SI) / Imperial (US) Units:** Instant unit toggle (`ml`/`fl oz`, `kg`/`lbs`, `cm`/`ft & in`, `km`/`mi`, `°C`/`°F`) while keeping all Room storage and calculations strictly in SI units.
- **Water / Hydration & Food / Nutrition Logging:** Local SQLCipher-backed hydration tracking (configurable daily goal) and meal logging paired with a deterministic **Mifflin-St Jeor BMR/TDEE & macro calculator** featuring non-clinical safety floors (never below `max(BMR, 1,200 / 1,500 kcal)` or deficits exceeding 25% of TDEE) and an optional **Hide calorie & weight targets** toggle.
- **Derived Resting HR (P10) & Wellness Intelligence:** Computes resting heart rate from the lowest 10th percentile of valid raw HR samples (30–220 bpm) inside the primary sleep window (≥20 samples required) when Health Connect lacks a reported value. Includes **14-day rolling baselines**, calibrated **HRR zone-minute Strain (0–21)**, **Dynamic Sleep Need / Sleep Debt**, **Weekly Cardio Points** (7-day rolling), and an encrypted **Behavior Journal**.
- **Jetpack Glance Home-Screen Widgets:** Three Lavender-themed widgets (**Recovery Snapshot**, **Water Quick-Add**, and **Daily Summary**) with App Lock privacy gating, localized copy, XML preview layouts, and static launcher preview images.
- **Instant EN / FR / ES / DE Localization:** Zero-restart in-app language switching across English, French, Spanish, and German.
- **Opt-In BYOK / LAN Ollama AI Insights:** Disabled by default (offline rule-based engine runs locally with zero network traffic). Opt-in BYOK supports Google Gemini (OpenAI endpoint), OpenRouter, or self-hosted LAN Ollama/LM Studio using **direct-identifier stripping / data minimization** (note: external cloud BYOK requests are linked to your API key and IP address by your provider — they are not anonymous to the provider). Includes an **EU AI Act Art. 50** automated-AI heading banner, hardened non-medical system prompt, HTTPS enforcement for public hosts, and inline `http://` warnings.
- **Device Security, Onboarding & Portability:** Zero-PII local **18+ adult attestation** on first launch, offline emergency support footers (`112` / `911`), optional **Biometric / Device Credential App Lock**, **Block Screenshots (`FLAG_SECURE`)**, sanitized local crash logs (`filesDir/crashes/`), **SAF JSON/CSV export**, in-app **Open Source Licenses**, and one-tap **Delete all local data & API keys**.

---

## 3. Not a Medical Device Disclaimer

**Lumen Health is NOT a medical device and is intended for general wellness and informational purposes only.**

It must not be used to diagnose, screen for, treat, cure, or prevent any disease or medical condition. Always consult a qualified healthcare professional regarding any medical concerns.

See [DISCLAIMER.md](DISCLAIMER.md), [PRIVACY.md](PRIVACY.md), and [SECURITY.md](SECURITY.md) for full legal, privacy, and security disclosures.

---

## 4. Credits & Licensing

- **Source Code:** Licensed under the **MIT License** — see [LICENSE](LICENSE).
- **Third-Party Notices:** See [NOTICE](NOTICE) for verbatim **SQLCipher Community Edition**, **OpenSSL**, **SQLite**, and **Apache-2.0** attributions.
- **UI Design Inspiration:** Original Lavender Home/Health layout concept by **`@uiux.adom`** on Instagram — reimplemented independently from scratch in Jetpack Compose.
- **Core Libraries:**
  - Kotlin & Jetpack Compose (Material 3)
  - AndroidX Room, SQLite KTX & Jetpack Glance
  - SQLCipher for Android (`net.zetetic:sqlcipher-android`)
  - AndroidX Health Connect (`androidx.health.connect:connect-client`)
  - AndroidX Biometric (`androidx.biometric:biometric`)

---

## 5. Build & Test Instructions

### Prerequisites
- JDK 17+ (or Android Studio's bundled JBR)
- Android SDK with API 37 platform & Build Tools `36.0.0`

### Run Unit Tests & Build Debug APK

**macOS / Linux:**
```bash
./gradlew testUniversalDebugUnitTest assembleUniversalDebug
```

**Windows (PowerShell):**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat testUniversalDebugUnitTest assembleUniversalDebug
```

### Install on a Physical Device
```powershell
adb install -r "app\build\outputs\apk\universal\debug\app-universal-debug.apk"
```

### Release Builds & Signing
Release signing reads credentials from an untracked `keystore.properties` file or `PULSEVAULT_KEYSTORE_PATH` / `PULSEVAULT_KEYSTORE_PASSWORD` / `PULSEVAULT_KEY_ALIAS` / `PULSEVAULT_KEY_PASSWORD` environment variables. If absent, `assembleUniversalRelease` builds an R8-shrunk unsigned APK cleanly.
