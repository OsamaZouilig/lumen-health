# Security Policy — Lumen Health (`1.3.0`, `versionCode = 8`)

## Core Privacy & Security Guarantees

- **Zero Telemetry / Zero Analytics:** Lumen Health contains no analytics, Crashlytics, advertising, or third-party tracking SDKs.
- **Release Logcat Stripping:** `app/proguard-rules.pro` strips `android.util.Log.{v,d,i}` and `isLoggable` via `-assumenosideeffects` in release builds so health metrics never appear in Logcat.
- **Read-Only Health Connect Access:** Granular read-only permissions (plus optional `READ_HYDRATION`). Lumen Health never writes to or deletes Health Connect records.
- **SQLCipher 16 KB Aligned Encrypted Storage:** Daily summaries, scores, water logs, food logs, and behavior journal entries reside in an on-device Room database (v5, non-destructive migrations) encrypted with **SQLCipher (`net.zetetic:sqlcipher-android:4.22.0`, AES-256, Android 15+ 16 KB ELF page-size compliant)** using a random 256-bit passphrase wrapped by a non-exportable **Android Keystore (`AES/GCM/NoPadding`)** key.
- **Full 4-Domain Backup Exclusion:** `android:allowBackup="false"`, `res/xml/backup_rules.xml`, and `res/xml/data_extraction_rules.xml` exclude `root`, `file`, `database`, and `sharedpref` from **both** `<cloud-backup>` and `<device-transfer>`.
- **Opt-In AI Insights, Art. 50 & Prompt Hardening:**
  - Default mode is **Offline Rule-Based** (`zero` network calls).
  - External BYOK cloud opt-in is gated behind an explicit non-anonymity disclosure dialog explaining that API key and IP address link requests to the provider account (recommending LAN Ollama or Offline mode).
  - Outgoing payloads undergo **direct-identifier stripping / data minimization** and are isolated inside XML delimiters (`<minimized_daily_metrics>`, `<user_followup>`) with strict system-prompt refusals (diagnosis, lab interpretation, medication dosing, therapy, self-harm/pro-ED guidance).
  - EU AI Act Art. 50 automated-AI heading banner is displayed prominently and accessibly inside `AiInsightsSheet`.
- **Transport Security:** `ByokOpenAiProvider` enforces HTTPS-only for public hosts; cleartext `http://` is allowed solely for RFC1918 / loopback LAN hosts with an inline warning.
- **API Key Storage & Complete Erasure:** BYOK API keys, base URLs, and model names are encrypted via Android Keystore (`AES/GCM/NoPadding`). **Delete all local data & API keys** wipes all encrypted Room tables (snapshots, scores, water, food, behavior journal) and AI configuration/keys.
- **Device & Widget Hardening:** Optional **Block Screenshots (`FLAG_SECURE`)**, **App Lock (Biometric / Device Credential)**, and safe widget gating (**Allow widgets while locked** defaults to `false`).
- **Wellness Safety Floors:** `NutritionCalculator` enforces non-clinical safety floors (`max(BMR, 1,200 kcal F / 1,500 kcal M / 1,350 unspecified)` and max `25%` TDEE deficit), plus a **Hide calorie & weight targets** toggle across Home, Health, and widgets.
- **Sanitized Local Crash Logs:** Uncaught exceptions write only version, SDK level, thread name, and a token-redacted stack trace to `filesDir/crashes/` (zero health data or API keys).

## Reporting a Vulnerability

Do not post exploit details or secrets in a public issue. Report security issues privately to the repository maintainer with:

1. Affected version / commit hash.
2. Minimal reproduction steps.
3. Potential impact and suggested mitigation (if known).

We aim to acknowledge reports promptly and publish a verified fix along with a summary of the change.
