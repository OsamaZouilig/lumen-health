# Contributing to Lumen Health

Thank you for helping improve **Lumen Health**! This guide keeps contributions clean, privacy-safe, and legally compatible with the MIT License.

---

## Quick Workflow

1. Fork this repository and create a focused feature or fix branch from `main`.
2. Run unit tests and build the universal debug APK before opening a pull request:
   ```bash
   ./gradlew testUniversalDebugUnitTest assembleUniversalDebug
   ```
   (On Windows PowerShell, use `.\gradlew.bat testUniversalDebugUnitTest assembleUniversalDebug`.)
3. Open a pull request describing *what* changed, *why*, and how you tested it.

---

## Coding & Architecture Conventions

- **Zero Telemetry / Offline-First:** Never add analytics, Crashlytics, ad SDKs, remote logging, or background network calls. External network access is allowed solely through the opt-in `ByokOpenAiProvider`.
- **SI-Only Persistence:** Store all Room entities, Health Connect reads, and domain calculations (`NutritionCalculator`, scoring, wellness intelligence) strictly in **SI units** (`ml`, `g`, `kg`, `cm`, `km`, `kcal`, `°C`). Perform Imperial conversions **only at the UI display and input layer** via `UnitFormatter`.
- **4-Language String Parity (`EN / FR / ES / DE`):** Every user-facing string must be added to all four resource files:
  - `app/src/main/res/values/strings.xml` (English)
  - `app/src/main/res/values-fr/strings.xml` (Français)
  - `app/src/main/res/values-es/strings.xml` (Español)
  - `app/src/main/res/values-de/strings.xml` (Deutsch)
- **Non-Medical Wellness Copy:** Keep all UI text, comments, and documentation strictly within general wellness phrasing (no disease names, diagnosis claims, or clinical threshold labels).
- **Unit Tests Required:** Changes to domain math, unit conversions, AI anonymization/guardrails, exports, or ViewModel state must include matching JUnit tests under `app/src/test/`.
- **Non-Destructive Room Migrations:** Any schema change requires a proper Room migration without wiping existing encrypted user data.

---

## Strict Prohibitions (Will Be Rejected)

To keep this public MIT repository legally clean and safe:

- **No proprietary or restricted SDK binaries:** Do **not** commit Samsung Health Sensor AARs (`samsung-health-sensor-api*.aar`), Watch SDK binaries, or other vendor-restricted files. Raw Wear OS sensor integration (`samsungRaw`) belongs in a separate repository.
- **No copyleft code copy-pastes:** Do **not** paste or incorporate `GPL`, `LGPL`, or `AGPL`-licensed source code into pull requests. All contributions must be original or compatible with the MIT License.
- **No secrets or personal data:** Never commit API keys, `local.properties`, `keystore.properties`, `signing.properties`, `*.jks`, `*.keystore`, `.env` files, or personal health exports.
- **Do not alter `LICENSE`:** Keep the verbatim SPDX MIT License text unmodified.

---

## Security Issues

For vulnerabilities, follow [SECURITY.md](SECURITY.md) and report privately via GitHub Private Vulnerability Reporting rather than opening a public issue.
