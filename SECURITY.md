# Security Policy — Lumen Health (`1.4.0`)

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `1.4.x` | Yes |
| `< 1.4.0` | No |

## Local Threat Model & Protections

Lumen Health is designed as an offline-first, zero-telemetry Android app where sensitive wellness data never leaves your device unless you explicitly opt into an external AI endpoint or run a manual SAF export.

- **Database Encryption:** On-device Room database (v6, non-destructive migrations) encrypted with **SQLCipher (`net.zetetic:sqlcipher-android:4.22.0`, AES-256, Android 15+ 16 KB ELF page-size compliant)**. The random 256-bit passphrase is wrapped by a non-exportable **Android Keystore (`AES/GCM/NoPadding`)** key. Optional nutrition profile inputs (height, weight, age) are stored strictly inside this encrypted database.
- **Backup & Transfer Exclusion:** `android:allowBackup="false"`, `res/xml/backup_rules.xml`, and `res/xml/data_extraction_rules.xml` exclude `root`, `file`, `database`, and `sharedpref` from **both** `<cloud-backup>` and Android 12+ `<device-transfer>`.
- **Authentication & Screen Protection:** Optional **Biometric / Device Credential App Lock** (`BiometricPrompt`), optional **Block Screenshots (`FLAG_SECURE`)**, and safe Glance widget gating (**Allow widgets while locked** defaults to `false`).
- **Release Logcat Stripping:** `app/proguard-rules.pro` strips `android.util.Log.{v,d,i}` and `isLoggable` in release builds via `-assumenosideeffects` so health metrics never appear in Logcat.
- **Network Transport & Opt-In AI Hardening:**
  - Zero network calls by default (**Offline Rule-Based** mode).
  - Plain HTTP is blocked globally via `network_security_config.xml` (`<base-config cleartextTrafficPermitted="false" />`). In the `github` flavor, plain HTTP is allowed **strictly on loopback** (`localhost` / `127.0.0.1`, e.g., an on-device server or `adb reverse tcp:11434 tcp:11434`); remote servers require HTTPS. The `play` flavor is strictly **HTTPS-only** with zero cleartext exceptions.
  - `ByokOpenAiProvider` enforces the same loopback/HTTPS policy in Kotlin and disables loopback cleartext completely when built with the `play` flavor.
  - External BYOK cloud opt-in requires explicit confirmation disclosing API-key and IP linkability. Outgoing payloads undergo direct-identifier stripping inside XML delimiters (`<minimized_daily_metrics>`, `<user_followup>`) with strict non-medical system-prompt refusals and an EU AI Act Art. 50 banner.
  - BYOK API keys, base URLs, and model names are encrypted via Android Keystore (`AES/GCM/NoPadding`) and wiped by **Delete all local data & API keys**.
- **Sanitized Local Crash Logs:** Uncaught exceptions write only app version, SDK level, thread name, and a token-redacted stack trace to `filesDir/crashes/` (zero health data or API keys).
- **Read-Only Health Connect & Safety Floors:** Granular read-only Health Connect access (plus optional `READ_HYDRATION`). `NutritionCalculator` enforces non-clinical safety floors (`max(BMR, 1,200 F / 1,500 M / 1,350 unspecified)` and max 25% TDEE deficit).

## Reporting a Vulnerability

Please do **not** open a public GitHub issue with exploit details, proof-of-concept payloads, or secrets.

Report vulnerabilities privately using **GitHub Private Vulnerability Reporting**:
1. Open the **Security** tab on this repository.
2. Select **Advisories → Report a vulnerability**.
3. Include the affected version or commit hash, minimal reproduction steps, potential impact, and any suggested mitigation.

We aim to acknowledge reports promptly and publish a verified fix with release notes.

If you cannot use GitHub Advisories, you may also email **samazouilig@outlook.fr** privately.

## Non-Commercial FOSS & EU Cyber Resilience Act (CRA) Notice

Lumen Health is **non-commercial free and open-source software (FOSS)** distributed under the MIT License without commercial support or fee. It provides **no EU Cyber Resilience Act (CRA) compliance attestations, CE markings, or commercial regulatory warranties** to downstream commercial integrators, distributors, or manufacturers incorporating this code into commercial products.
