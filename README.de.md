[English](README.md) | [Français](README.fr.md) | [Español](README.es.md) | **Deutsch**

# Lumen Health

![Version 1.3.0](https://img.shields.io/badge/Version-1.3.0-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**Lumen Health** ist ein **Local-First**, telemetriefreies und verschlüsseltes Wellness-Dashboard für Android auf Basis von Kotlin und Jetpack Compose. Es liest deine täglichen Werte über Health Connect aus, speichert sie ausschließlich lokal in einer AES-256-verschlüsselten SQLCipher-Datenbank (geschützt durch den Android Keystore) und liefert klare, nachvollziehbare Trends ohne Entwickler-Server oder Tracking.

---

## KI-Transparenz & Haftungsausschluss

> **Kein Medizinprodukt.** Lumen Health dient ausschließlich dem allgemeinen Wohlbefinden und der persönlichen Information (EU-MDR Erwägungsgrund 19 / FDA General Wellness Category 1). Es ist nicht dazu bestimmt, gesundheitliche Beschwerden zu diagnostizieren, zu behandeln, zu heilen oder zu verhindern, und ersetzt niemals den Rat medizinischen Fachpersonals. Siehe [DISCLAIMER.md](DISCLAIMER.md) für vollständige Hinweise.

- **Integrierter KI-Assistent (optional, standardmäßig deaktiviert):**
  - Der Standardmodus ist **Offline (regelbasiert)** und führt **keinerlei** Netzwerkaufrufe aus.
  - Wenn du **BYOK Cloud** oder **LAN Ollama** ausdrücklich aktivierst, wird der Assistent klar als **automatisierte KI — kein Mensch und kein Arzt** gekennzeichnet (EU AI Act Art. 50).
  - Ausgehende Zusammenfassungen nutzen **Entfernung direkter Kennungen / Datenminimierung** (keine Namen, E-Mails, Daten, rohen Zeitstempel, GPS- oder Health-Connect-IDs). **Dies ist keine rechtliche Anonymisierung** bei Nutzung eines persönlichen Cloud-API-Schlüssels, da dein API-Schlüssel und deine IP-Adresse Anfragen mit deinem Anbieterkonto verknüpfen. Freitext-Antworten umgehen diese Filterung und gehen direkt an den konfigurierten Endpunkt.
  - KI-Antworten können ungenau sein und stellen niemals eine medizinische Beratung dar.
- **KI-unterstützte Entwicklung:**
  - Dieses Repository wurde mit KI-Codierunterstützung (**Gemini / Antigravity** — ~99 % von Code, Tests und Dokumentation) erstellt und vom Maintainer geleitet, geprüft, auf echter Android-Hardware getestet und veröffentlicht.

---

## Hauptfunktionen

- **Schreibgeschützte Health-Connect-Synchronisation:** Granulare Berechtigungen für Herzfrequenz, Ruheherzfrequenz, Schlafsitzungen & -phasen, Schritte, Training, SpO₂, Blutdruck und optionale Hydration (`HydrationRecord`). Teilberechtigungen werden sauber abgefangen.
- **Verschlüsselter lokaler Speicher:** **Room + SQLCipher `4.22.0` (AES-256, 16-KB-ELF-Seitengröße)** mit einer zufälligen 256-Bit-Passphrase, geschützt durch einen nicht exportierbaren **Android-Keystore-Schlüssel (`AES/GCM/NoPadding`)**.
- **Null Telemetrie & Backup-Ausschluss:** Keine Entwickler-Server, Konten, Analytics, Crashlytics oder Werbe-SDKs. `android:allowBackup="false"`, `backup_rules.xml` und `data_extraction_rules.xml` schließen `root`, `file`, `database` und `sharedpref` von Cloud-Backups sowie Android-12+-Geräteübertragungen aus.
- **Geräte- & Bildschirmschutz:** Optionale **biometrische / Geräte-PIN-Sperre**, **Screenshot-Sperre (`FLAG_SECURE`)**, bereinigte lokale Absturzprotokolle (`filesDir/crashes/`) und lokale **18+-Bestätigung** ohne Identitätsdaten beim ersten Start.
- **Metrische (SI) / Imperiale (US) Einheiten:** Sofortige Umschaltung (`ml`/`fl oz`, `kg`/`lbs`, `cm`/`ft & in`, `km`/`mi`, `°C`/`°F`) bei strikter SI-Speicherung in Room.
- **Abgeleitete Ruhe-HF (P10) & 14-Tage-Referenz:** Berechnet die Ruheherzfrequenz aus dem unteren 10. Perzentil gültiger Schlaf-Messwerte (≥20 Messpunkte), falls kein gemeldeter Wert vorliegt. Enthält Kaltstart-Kalibrierung (`Kalibrierung X/3`), transparente „Wie wird das berechnet?“-Ansichten und eine abtastratenunabhängige **Belastungsformel (0–21)**.
- **Wellness-Kennzahlen:** Dynamischer **Schlafbedarf / Schlafdefizit**, rollierende 7-Tage-**Wochen-Cardiopunkte** und ein verschlüsseltes tägliches **Gewohnheiten**-Journal.
- **Wasser & Ernährung:** Lokales Hydrations- und Mahlzeitentracking samt deterministischem **Mifflin-St-Jeor-BMR/TDEE- & Makrorechner** mit nicht-klinischen Sicherheitsuntergrenzen (`max(BMR, 1.200 / 1.500 kcal)` und max. 25 % Defizit) sowie optionaler Einstellung **Kalorien- und Gewichtsziele ausblenden**.
- **Jetpack-Glance-Widgets:** Drei Widgets im Lavendel-Stil (**Erholung**, **Wasser schnell hinzufügen** und **Tagesübersicht**) mit App-Lock-Datenschutz, lokalisierten Texten, XML-Vorschaulayouts und statischen Launcher-Vorschaubildern.
- **Sofortige Lokalisierung:** Neustartfreier Wechsel zwischen **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)** und **Deutsch (`DE`)**.
- **Datenexport & Löschung:** Lokaler JSON-/CSV-Export per Android Storage Access Framework (SAF) sowie Ein-Tipp-Löschung aller Room-Tabellen und Keystore-verschlüsselten KI-Schlüssel.

---

## Screenshots

Screenshots werden in `docs/screenshots/` veröffentlicht:

| Start | Gesundheit | Datenschutz & KI | Glance-Widgets |
| :---: | :---: | :---: | :---: |
| ![Start](docs/screenshots/home.png) | ![Gesundheit](docs/screenshots/health.png) | ![Datenschutz](docs/screenshots/privacy.png) | ![Widgets](docs/screenshots/widgets.png) |

---

## Erstellen & Installieren

### Voraussetzungen
- JDK 17+ (oder das gebündelte JBR von Android Studio)
- Android SDK mit API-37-Plattform und Build Tools `36.0.0`

### Unit-Tests ausführen & Debug-APK erstellen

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

### Auf einem physischen Gerät installieren
```bash
adb install -r "app/build/outputs/apk/universal/debug/app-universal-debug.apk"
```

### Release-Signierung
Die Release-Signierung liest Zugangsdaten aus einer nicht versionierten `keystore.properties` oder Umgebungsvariablen (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). Fehlen diese, erstellt `assembleUniversalRelease` eine unsignierte, R8-optimierte APK.

---

## Repository-Grenze (`samsungRaw`)

Direktes Wear-OS-Sensorstreaming (`samsungRaw`) liegt in einem **separaten Repository**, um eingeschränkte Samsung-SDK-Binärdateien (z. B. `samsung-health-sensor-api*.aar`) aus diesem öffentlichen MIT-Repository fernzuhalten. Dieses Repository enthält ausschließlich die offene `universal`-Variante für Health Connect.

---

## Dokumentation & Rechtliches

- [LICENSE](LICENSE) — MIT-Lizenz (nur Quellcode)
- [NOTICE](NOTICE) — Drittanbieter-Hinweise (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) & Markenhinweis
- [DISCLAIMER.md](DISCLAIMER.md) — Nicht-medizinische Wellness-Hinweise (EN / FR, *Loi Toubon*) & EU-Zivilrechts-Salvatorikklausel
- [PRIVACY.md](PRIVACY.md) — Lokale Datenschutzerklärung, Health-Connect-Limited-Use-Zusage & BYOK-Hinweise (EN / FR)
- [SECURITY.md](SECURITY.md) — Bedrohungsmodell, unterstützte Versionen, private Schwachstellenmeldung & CRA-Hinweis
- [CONTRIBUTING.md](CONTRIBUTING.md) — Beitragsrichtlinien, Konventionen & unzulässige Einreichungen

---

## Danksagung

- **UI-Design-Inspiration:** Ursprüngliches Lavender-Home/Health-Konzept von **`@uiux.adom`** auf Instagram — eigenständig in Jetpack Compose neu umgesetzt.
- **Kernbibliotheken:** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance und AndroidX Biometric.
