[English](README.md) | [Français](README.fr.md) | [Español](README.es.md) | **Deutsch**

# Lumen Health

![Version v1.4.3](https://img.shields.io/badge/Version-v1.4.3-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**Ein privates Wellness-Dashboard für Android, das Health-Connect-Daten in verständliche Tagestrends verwandelt — ganz ohne Konten oder Entwickler-Tracking.**

Mit Kotlin und Jetpack Compose entwickelt, liest Lumen Health deine Health-Connect-Werte schreibgeschützt aus, speichert alles in einer AES-256-verschlüsselten SQLCipher-Datenbank (geschützt durch den Android Keystore) und erklärt jede Berechnung transparent.

---

## Screenshots (Demo-Modus)

| Start · Schritte & HF | Start · SpO₂, Wasser & Score | Gesundheit · Last & Ringe | KI-Einblicke |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/en/1.png" width="210" alt="Startbildschirm mit Schrittdiagramm und Herzfrequenz im Demo-Modus" /> | <img src="docs/screenshots/en/2.png" width="210" alt="Startbildschirm mit SpO2, Tages-Score, Wasser und Ernährung" /> | <img src="docs/screenshots/en/3.png" width="210" alt="Gesundheitsbildschirm mit Tagesbelastung 0-100 und Aktivitätsringen" /> | <img src="docs/screenshots/en/4.png" width="210" alt="KI-Wellnesseinblicke im lokalen Regelmodus" /> |

---

## Aktuelle Version herunterladen

- **GitHub Releases (Signierte APK):** Lade **`v1.4.3`** (`com.lumenhealth.app`) von **[GitHub Releases](https://github.com/OsamaZouilig/lumen-health/releases/latest)** herunter.
- **Automatische Updates via Obtainium:** Füge `https://github.com/OsamaZouilig/lumen-health` in **[Obtainium](https://github.com/ImranR98/Obtainium)** hinzu, um signierte `githubRelease`-APKs (`com.lumenhealth.app`) direkt ohne Drittanbieter-Store zu beziehen.
- **F-Droid:** Merge Request eingereicht — **[fdroid/fdroiddata!65285](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/65285)**.
- **Google Play Store:** Geplant (`play`-Variante vorbereitet).

> **Installations- & Prüftipp:** Aktiviere *Unbekannte Apps installieren* für deinen Browser oder Obtainium und prüfe vor der Installation die SHA-256-Prüfsumme der APK aus den GitHub-Release-Notes.

> **Release-Varianten & Paket-ID-Migration**
> - **GitHub- / F-Droid-APK (`githubRelease`):** Umfasst erweiterte Health-Connect-Berechtigungen (`READ_OXYGEN_SATURATION`, `READ_BLOOD_PRESSURE`) sowie Loopback-Ollama-Unterstützung (`localhost` / `127.0.0.1`).
> - **Google-Play-AAB (`playRelease`, geplant):** Strikt HTTPS-only mit reduzierten Health-Connect-Berechtigungen gemäß Play-Store-Richtlinien.
> - **Wechsel von `com.pulsevault.app` (`<= v1.4.1`):** Android behandelt `com.lumenhealth.app` als neue App. Exportiere vor dem Wechsel ein verschlüsseltes Backup (**Datenschutz → Verschlüsseltes ZIP**) und stelle es in der neuen App wieder her (**Datenschutz → ZIP wiederherstellen**).

---

## KI-Transparenz & Haftungsausschluss

> **Allgemeine Wellness-App — kein zertifiziertes oder bewertetes Medizinprodukt.** Nach unserer eigenen Einschätzung dient Lumen Health ausschließlich dem allgemeinen Wohlbefinden und der persönlichen Information. Sie ist kein zertifiziertes, zugelassenes oder bewertetes Medizinprodukt, ist nicht dazu bestimmt, gesundheitliche Beschwerden zu diagnostizieren, zu behandeln, zu heilen oder zu verhindern, und ersetzt niemals den Rat medizinischen Fachpersonals. Siehe [DISCLAIMER.md](DISCLAIMER.md) für vollständige Hinweise.

- **Integrierter KI-Assistent (optional, standardmäßig deaktiviert):**
  - Der Standardmodus ist **Offline (regelbasiert)** und führt **keinerlei** Netzwerkaufrufe aus.
  - Wenn du **BYOK Cloud** oder **Lokales Ollama (Loopback)** ausdrücklich aktivierst, wird der Assistent klar als **automatisierte KI — kein Mensch und kein Arzt** gekennzeichnet (EU AI Act Art. 50).
  - Klartext-HTTP wird in der `github`-Variante ausschließlich auf **Loopback** (`localhost` / `127.0.0.1`, z. B. Server auf dem Gerät oder `adb reverse tcp:11434 tcp:11434`) unterstützt. Entfernte Server erfordern HTTPS. Die `play`-Variante ist strikt HTTPS-only ohne jede Klartext-Ausnahme.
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
- **Abgeleitete Ruhe-HF (P10) & 14-Tage-Referenz:** Berechnet die Ruheherzfrequenz aus dem unteren 10. Perzentil gültiger Schlaf-Messwerte (≥20 Messpunkte), falls kein gemeldeter Wert vorliegt. Enthält Kaltstart-Kalibrierung (`Kalibrierung X/3`), transparente „Wie wird das berechnet?“-Ansichten und eine abtastratenunabhängige **Tagesbelastungsformel (0–100)**.
- **Wellness-Kennzahlen:** Dynamischer **Schlafbedarf / Schlafdefizit**, rollierende 7-Tage-**Wochen-Cardiopunkte** und ein verschlüsseltes tägliches **Gewohnheiten**-Journal.
- **Wasser & Ernährung:** Lokales Hydrations- und Mahlzeitentracking samt deterministischem **Mifflin-St-Jeor-BMR/TDEE- & Makrorechner** mit nicht-klinischen Sicherheitsuntergrenzen (`max(BMR, 1.200 / 1.500 kcal)` und max. 25 % Defizit) sowie optionaler Einstellung **Kalorien- und Gewichtsziele ausblenden**.
- **Jetpack-Glance-Widgets:** Drei Widgets im Lavendel-Stil (**Erholung**, **Wasser schnell hinzufügen** und **Tagesübersicht**) mit App-Lock-Datenschutz, lokalisierten Texten, XML-Vorschaulayouts und statischen Launcher-Vorschaubildern.
- **Sofortige Lokalisierung:** Neustartfreier Wechsel zwischen **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)** und **Deutsch (`DE`)**.
- **Verschlüsseltes ZIP-Backup, Export & Demo-Modus:** Export/Wiederherstellung passwortgeschützter **AES-256-`.zip`-Archive** (plus unverschlüsseltes JSON/CSV mit Warnhinweis), Ein-Tipp-Löschung aller Daten/Schlüssel sowie ein reiner RAM-**Demo-Modus**.

---

## Architektur

```mermaid
flowchart LR
    HC["Health Connect\n(schreibgeschützt)"] --> REPO["Repository & Domänenlogik\n(deterministische Berechnung)"]
    REPO --> DB["Verschlüsseltes Room + SQLCipher\n(AES-256 / Android Keystore)"]
    DB --> UI["Jetpack Compose UI"]
    DB --> W["Glance-Widgets"]
    DB --> AI["Lokales Ollama oder\nBYOK-Cloud-KI (optional)"]
```

---

## Verifizierung & Tests (`v1.4.3`)

- **Unit-Tests:** `85/85` bestanden (`22` Suites, `0` Fehler, `0` Abstürze, `0` übersprungen) via `./gradlew testGithubDebugUnitTest`.
- **Signierte Release-Artefakte:** `githubRelease`-APK und `playRelease`-AAB sind R8-optimiert, signiert und mit `apksigner verify --print-certs` bzw. `jarsigner -verify` geprüft.
- **16-KB-ELF-Ausrichtung:** Mit `zipalign -c -P 16 -v 4` verifiziert (Android-15+-kompatibel).
- **Saubere F-Droid-Metadaten:** Gradle `dependenciesInfo` ist deaktiviert (`includeInApk = false`, `includeInBundle = false`) — `0` Abhängigkeits-Metadateneinträge in APK und AAB.

---

## Bekannte Einschränkungen

- **Ausschließlich lokal:** Keine automatische Cloud-Synchronisation. Backups und Gerätewechsel erfolgen manuell per passwortgeschütztem **AES-256-`.zip`**-Export und -Import.
- **Erfordert Health Connect:** Biometrische Daten hängen von Health Connect unter Android sowie kompatiblen Fitness-Apps oder Wearables ab.
- **Referenz-Kalibrierung:** Die rollierenden 14-Tage-Referenzen und Erholungswerte benötigen mindestens 3 synchronisierte Tage (`Kalibrierung X/3`) zur Stabilisierung (Kaltstart).
- **Nur allgemeine Wellness-Schätzungen:** Scores und Ziele dienen der Information — kein zertifiziertes oder bewertetes Medizinprodukt.
- **Optionale BYOK-Cloud-KI ist nicht anonym:** Externe Anbieter erhalten minimierte Daten samt deinem persönlichen API-Schlüssel und deiner IP-Adresse. Nutze den **Offline-Regelmodus** oder Loopback-**Ollama** für null Datenübertragung.

---

## Aus dem Quellcode erstellen

### Voraussetzungen
- JDK 17+ (oder das gebündelte JBR von Android Studio)
- Android SDK mit API-37-Plattform und Build Tools `36.0.0`

### Unit-Tests ausführen & Release-Artefakte erstellen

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

### Auf einem physischen Gerät installieren
```bash
adb install -r "app/build/outputs/apk/github/release/app-github-release.apk"
```

### Release-Signierung
Die Release-Signierung liest Zugangsdaten aus einer nicht versionierten `keystore.properties` oder Umgebungsvariablen (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). Fehlen diese, erstellen `assembleGithubRelease` / `bundlePlayRelease` unsignierte, R8-optimierte Artefakte.

---

## Dokumentation & Rechtliches

- [LICENSE](LICENSE) — MIT-Lizenz (nur Quellcode)
- [NOTICE](NOTICE) — Drittanbieter-Hinweise (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) & Markenhinweis
- [DISCLAIMER.md](DISCLAIMER.md) — Nicht-medizinische Wellness-Hinweise (EN / FR, *Loi Toubon*) & EU-Zivilrechts-Salvatorikklausel
- [PRIVACY.md](PRIVACY.md) — Lokale Datenschutzerklärung, Health-Connect-Limited-Use-Zusage & BYOK-Hinweise (EN / FR) · Statisches HTML: [docs/privacy.html](docs/privacy.html)
- [SECURITY.md](SECURITY.md) — Bedrohungsmodell, unterstützte Versionen, private Schwachstellenmeldung & CRA-Hinweis
- [CONTRIBUTING.md](CONTRIBUTING.md) — Beitragsrichtlinien, Konventionen & unzulässige Einreichungen

---

## Danksagung

- **UI-Design-Inspiration:** Ursprüngliches Lavender-Home/Health-Konzept von **`@uiux.adom`** auf Instagram — eigenständig in Jetpack Compose neu umgesetzt.
- **Kernbibliotheken:** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance und AndroidX Biometric.
