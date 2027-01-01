# Privacy Policy / Politique de confidentialité — Lumen Health (`1.4.0`)

## English

### Local-First Architecture (CNIL "Simple Software" Safe Harbor)
Lumen Health is engineered around a strict **local-first, zero-telemetry** design aligned with GDPR data minimization principles and French **CNIL** guidance for local-only personal tools (*logiciel simple* — no remote processing operated by the developer):

- **No Developer Servers:** There are no Lumen Health servers, user accounts, analytics, Crashlytics, advertising SDKs, or crash telemetry pipelines.
- **Encrypted On-Device Storage:** Daily biometric summaries, scores, water logs, food logs, behavior journal entries, and optional **nutrition profile inputs (height, weight, and age, if entered for Mifflin-St Jeor BMR/TDEE calculations)** are stored strictly inside the encrypted local **Room + SQLCipher `4.22.0` (AES-256)** database. These optional body-metric inputs are used solely for the local nutrition and weight-management features and never leave your device. The random 256-bit passphrase is encrypted by a non-exportable **Android Keystore (`AES/GCM/NoPadding`)** key.
- **Zero-PII Onboarding:** The 18+ confirmation is stored locally as a single boolean flag (`adult_attestation_accepted`) — no birthdate, name, or email is collected.
- **Cloud Backup & Android 12+ Device-to-Device (D2D) Transfer Exclusion:** `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` explicitly exclude `root`, `file`, `database`, and `sharedpref` domains from **both** `<cloud-backup>` and `<device-transfer>`.

### Google Health Connect Limited Use Pledge
Lumen Health requests granular **read-only** access to Health Connect (`HeartRate`, `RestingHeartRate`, `SleepSession`, `Steps`, `ExerciseSession`, `OxygenSaturation`, `BloodPressure`, and optional `Hydration`). It never writes to or deletes Health Connect records.

> **"The use of information received from Health Connect will adhere to the Health Connect Permissions policy, including the Limited Use requirements."**

- Data is read exclusively to compute local wellness scores and display charts to the user on the same device.
- Data is **never** sold, rented, used for advertising, used to train general models, or transferred to data brokers or third parties.

### Optional AI Insights & BYOK Cloud Non-Anonymity Disclosure
- By default, **Offline Rule-Based** mode is active and performs **zero** network requests.
- If you explicitly opt into **BYOK Cloud AI** or **Local Ollama (loopback)** and tap **Generate insight**, Lumen Health applies **direct-identifier stripping / data minimization** (allow-listed numeric/status fields wrapped in `<minimized_daily_metrics>` — no names, emails, dates, raw timestamps, GPS, or Health Connect IDs).
- **Important disclosure (not legal anonymization):** Requests sent to external **cloud BYOK providers** are **NOT legally anonymous** to that provider, because your personal **API key** and **IP address** link requests to your provider account. Free-text follow-up replies inside `<user_followup>` bypass direct-identifier stripping and are sent directly to your configured endpoint. For complete privacy with zero external transmission, use **Offline Rule-Based** mode or a loopback-only **Ollama** server (`localhost` / `127.0.0.1` via an on-device server or `adb reverse tcp:11434 tcp:11434` on the `github` flavor; remote servers require HTTPS, and the `play` flavor is strictly HTTPS-only).
- Follow-up chat transcripts remain strictly ephemeral in memory and are never written to Room, SharedPreferences, Logcat, or crash logs.

### Home-Screen Widgets & Lock Privacy
When **App Lock (Biometric / Device Credential)** is enabled, Glance home-screen widgets default to a neutral locked placeholder and disable quick-add actions unless you explicitly enable **Allow widgets while locked** in Privacy settings.

### SAF Export Responsibility, Encrypted ZIP Backup & One-Tap Local Wipe
- **Encrypted ZIP Backup (Recommended):** Export and restore standard password-protected WinZip **AES-256** `.zip` archives via Android Storage Access Framework (`Privacy → Encrypted ZIP / Restore ZIP`). Your password is never stored and cannot be recovered.
- **Unencrypted Export (JSON / CSV):** Protected by an explicit warning dialog. Once exported outside the app, plain JSON and CSV files are **no longer encrypted by SQLCipher** and protecting or deleting them is your responsibility.
- **Delete All Local Data:** Tap **Delete all local data & API keys** in Privacy settings to permanently wipe Room tables, close/delete the SQLCipher DB file, remove Keystore keys (`pulsevault_sqlcipher_kek`, `pulsevault_ai_config_kek`), preferences, and local crash reports. Health Connect records remain untouched.

### Contact
For privacy questions or requests, contact: **samazouilig@outlook.fr**.

---

## Français

### Architecture locale (« logiciel simple » — alignée CNIL)
Lumen Health repose sur une conception strictement **locale et sans télémétrie**, conforme au principe de minimisation du RGPD et à la notion de *logiciel simple* de la **CNIL** (aucun traitement distant opéré par le développeur) :

- **Aucun serveur développeur :** Il n'existe ni serveur Lumen Health, ni compte utilisateur, ni analytics, ni Crashlytics, ni SDK publicitaire, ni télémétrie de plantage.
- **Stockage local chiffré :** Les résumés quotidiens, scores, journaux d'eau, d'alimentation, d'habitudes et les éventuelles **données optionnelles du profil nutritionnel (taille, poids et âge, si saisies pour le calcul Mifflin-St Jeor MB/TDEE)** restent strictement stockés dans la base locale chiffrée **Room + SQLCipher `4.22.0` (AES-256)**. Ces informations relèvent uniquement des fonctionnalités locales de nutrition et de suivi du poids et ne quittent jamais votre appareil. La phrase secrète aléatoire 256 bits est chiffrée par une clé non exportable **Android Keystore (`AES/GCM/NoPadding`)**.
- **Démarrage sans donnée d'identité :** L'attestation 18+ est enregistrée localement via un simple booléen (`adult_attestation_accepted`) — aucune date de naissance, aucun nom et aucun e-mail n'est collecté.
- **Exclusion des sauvegardes cloud et transferts Android 12+ (D2D) :** `android:allowBackup="false"`, `backup_rules.xml` et `data_extraction_rules.xml` excluent explicitement les domaines `root`, `file`, `database` et `sharedpref` de `<cloud-backup>` **et** de `<device-transfer>`.

### Engagement d'utilisation limitée (Google Health Connect)
Lumen Health demande un accès granulaire en **lecture seule** à Health Connect (`HeartRate`, `RestingHeartRate`, `SleepSession`, `Steps`, `ExerciseSession`, `OxygenSaturation`, `BloodPressure` et `Hydration` optionnel). L'application n'écrit ni ne supprime jamais d'enregistrements dans Health Connect.

> *« L'utilisation des informations reçues depuis Health Connect respecte strictement la politique d'autorisations Health Connect, y compris les exigences d'utilisation limitée (Limited Use). »*

- Les données sont lues uniquement pour calculer des scores locaux et afficher vos graphiques sur le même appareil.
- Les données ne sont **jamais** vendues, louées, utilisées pour la publicité, utilisées pour entraîner des modèles généraux ni transférées à des courtiers en données ou à des tiers.

### Analyses IA optionnelles et non-anonymat BYOK
- Par défaut, le mode **Hors ligne (règles locales)** est actif et n'effectue **aucune** requête réseau.
- Si vous activez explicitement **BYOK Cloud** ou **Ollama local (loopback)** et appuyez sur **Générer l'analyse**, Lumen Health applique une **suppression des identifiants directs / minimisation des données** (champs numériques/statuts autorisés encapsulés dans `<minimized_daily_metrics>` — sans nom, e-mail, date, horodatage brut, GPS ni ID Health Connect).
- **Avertissement important (pas une anonymisation juridique) :** Les requêtes envoyées à un **fournisseur cloud BYOK** externe ne sont **PAS juridiquement anonymes** pour ce fournisseur, car votre **clé API** et votre **adresse IP** relient les requêtes à votre compte. Les réponses en texte libre dans `<user_followup>` contournent ce filtrage et sont envoyées directement à votre fournisseur configuré. Pour une confidentialité totale sans transmission externe, privilégiez le mode **Hors ligne** ou un serveur **Ollama en loopback** (`localhost` / `127.0.0.1` via un serveur sur l'appareil ou `adb reverse tcp:11434 tcp:11434` sur la variante `github` ; les serveurs distants exigent HTTPS et la variante `play` est strictement HTTPS-only).
- Les échanges de suivi restent strictement éphémères en mémoire et ne sont jamais enregistrés dans Room, SharedPreferences, Logcat ou les journaux de plantage.

### Widgets et confidentialité au verrouillage
Lorsque le **Verrouillage de l'application (biométrie / code)** est activé, les widgets Glance affichent par défaut un état verrouillé neutre et désactivent l'ajout rapide, sauf si vous activez explicitement **Autoriser les widgets lorsque verrouillé**.

### Responsabilité d'export SAF et effacement local en un geste
- **Export (JSON / CSV) :** Vous pouvez exporter votre historique via l'Android Storage Access Framework (`Confidentialité → Exporter JSON / CSV`). Une fois exportés hors de l'application, ces fichiers **ne sont plus chiffrés par SQLCipher** : leur protection et leur suppression relèvent de votre responsabilité.
- **Tout supprimer localement :** Le bouton **Supprimer toutes les données locales et clés API** efface définitivement toutes les tables Room (résumés, scores, eau, repas, journal d'habitudes) ainsi que les paramètres et clés IA chiffrés par le Keystore. Les données Health Connect restent intactes.

### Contact
Pour toute question relative à la confidentialité : **samazouilig@outlook.fr**.
