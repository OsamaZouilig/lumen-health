# Privacy Policy — Lumen Health (`1.3.0`)

## Local-First Architecture (CNIL-Aligned Data Minimization)
Lumen Health is engineered around a strict **local-first, zero-telemetry** design aligned with GDPR data minimization principles and French **CNIL** guidance on personal health applications:

- **No Developer Backend:** There are no Lumen Health servers, accounts, analytics, Crashlytics, advertising SDKs, or telemetry pipelines.
- **On-Device Encrypted Storage:** Biometric daily summaries, scores, water logs, food logs, and behavior journal entries are stored locally in a **Room + SQLCipher (AES-256)** database. The random 256-bit passphrase is encrypted by a non-exportable **Android Keystore (`AES/GCM/NoPadding`)** key.
- **Zero Birthdate / Zero Identity Onboarding:** The 18+ confirmation is stored locally as a single boolean flag (`adult_attestation_accepted`) — no birthdate, name, or email is collected.
- **Cloud Backup & Device Transfer Exclusion:** `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` explicitly exclude `root`, `file`, `database`, and `sharedpref` domains from both `<cloud-backup>` and `<device-transfer>`.

## Google Health Connect Limited Use Pledge
Lumen Health requests granular **read-only** access to Health Connect (`HeartRate`, `RestingHeartRate`, `SleepSession`, `Steps`, `ExerciseSession`, `OxygenSaturation`, `BloodPressure`, and optional `Hydration`). It never writes to or deletes Health Connect records.

The use of information received from Health Connect adheres strictly to the **Health Connect Permissions policy**, including the **Limited Use** requirements:
- Data is read exclusively to compute local wellness scores and display charts to the user on the same device.
- Data is **never** sold, rented, used for advertising, used to train general models, or transferred to data brokers or third parties.

## Optional AI Insights & Non-Anonymity Disclosure (BYOK / LAN Ollama)
- By default, **Offline Rule-Based** mode is active and performs **zero** network requests.
- If you explicitly opt into **BYOK / LAN Ollama** and tap **Generate insight**, Lumen Health applies **direct-identifier stripping / data minimization** (14 allow-listed numeric/status fields wrapped in `<minimized_daily_metrics>` — no names, emails, dates, raw timestamps, GPS, or Health Connect IDs).
- **Important non-anonymity disclosure:** Requests to external **cloud BYOK providers** are **NOT anonymous** to the provider, because your **API key** and **IP address** link requests to your provider account. Free-text follow-up replies inside `<user_followup>` bypass direct-identifier stripping and are sent directly to your configured endpoint. For complete privacy with zero external transmission, use **Offline Rule-Based** mode or self-hosted **LAN Ollama**.
- Follow-up chat transcripts remain strictly ephemeral in memory and are never written to Room, SharedPreferences, Logcat, or crash logs.

## Home-Screen Widgets & Lock Privacy
When **App Lock (Biometric / PIN)** is enabled, Glance home-screen widgets default to a neutral locked placeholder and disable quick-add actions unless you explicitly enable **Allow widgets while locked** in Privacy settings.

## Your Rights & Local Control (Export / Erasure)
Because all data resides solely on your device, you have immediate full control:
- **Export:** Export your local database anytime as JSON or CSV via Android Storage Access Framework (`Privacy → Export JSON / Export CSV`).
- **Delete:** Tap **Delete all local data & API keys** in Privacy settings to permanently wipe all Room tables (snapshots, scores, water, food, behavior journal) and Keystore-encrypted AI settings/API keys. Health Connect records remain untouched.
