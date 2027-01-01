[English](README.md) | [Français](README.fr.md) | **Español** | [Deutsch](README.de.md)

# Lumen Health

![Version v1.4.3](https://img.shields.io/badge/Version-v1.4.3-7F569C)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)
![Android / Jetpack Compose](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)
![Offline-First](https://img.shields.io/badge/Privacy-Offline--First-5B4B6B)
![Languages: EN / FR / ES / DE](https://img.shields.io/badge/Languages-EN%20%7C%20FR%20%7C%20ES%20%7C%20DE-9A7CB0)

**Un panel de bienestar privado para Android que convierte los datos de Health Connect en tendencias diarias comprensibles — sin cuentas ni rastreo del desarrollador.**

Construido con Kotlin y Jetpack Compose, Lumen Health lee tus datos de Health Connect en modo de solo lectura, los guarda en una base SQLCipher AES-256 protegida por Android Keystore y explica cada puntuación con transparencia.

---

## Capturas de pantalla (Modo demo)

| Inicio · Pasos y FC | Inicio · SpO₂, Agua y Punt. | Salud · Carga y Anillos | Análisis IA |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/en/1.png" width="210" alt="Pantalla de inicio con pasos y frecuencia cardíaca en modo demo" /> | <img src="docs/screenshots/en/2.png" width="210" alt="Pantalla de inicio con SpO2, puntuación diaria, agua y nutrición" /> | <img src="docs/screenshots/en/3.png" width="210" alt="Pantalla de salud con Carga diaria 0-100 y anillos de actividad" /> | <img src="docs/screenshots/en/4.png" width="210" alt="Panel de análisis de bienestar IA en modo local" /> |

---

## Descargar la última versión

- **GitHub Releases (APK firmado):** Descarga **`v1.4.3`** (`com.lumenhealth.app`) desde **[GitHub Releases](https://github.com/OsamaZouilig/lumen-health/releases/latest)**.
- **Actualización automática con Obtainium:** Añade `https://github.com/OsamaZouilig/lumen-health` en **[Obtainium](https://github.com/ImranR98/Obtainium)** para obtener directamente el APK `githubRelease` firmado (`com.lumenhealth.app`) sin tiendas intermediarias.
- **F-Droid:** Merge Request de envío abierta — **[fdroid/fdroiddata!65285](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/65285)**.
- **Google Play Store:** Planeado (variante `play` preparada).

> **Instalación y verificación:** Activa *Instalar aplicaciones desconocidas* para tu navegador u Obtainium y compara la suma SHA-256 del APK con la indicada en las notas de la versión en GitHub antes de instalar.

> **Variantes de lanzamiento y migración de ID de paquete**
> - **APK GitHub / F-Droid (`githubRelease`):** Incluye permisos más amplios de Health Connect (`READ_OXYGEN_SATURATION`, `READ_BLOOD_PRESSURE`) y soporte de Ollama en loopback (`localhost` / `127.0.0.1`).
> - **AAB Google Play (`playRelease`, planeado):** Estrictamente HTTPS-only y permisos reducidos de Health Connect para cumplir las políticas de Play Store.
> - **Migración desde `com.pulsevault.app` (`<= v1.4.1`):** Android trata `com.lumenhealth.app` como una aplicación nueva. Exporta una copia cifrada (**Privacidad → ZIP cifrado**) antes de cambiar y restáurala en la nueva app (**Privacidad → Restaurar ZIP**).

---

## Transparencia de IA y descargo de responsabilidad

> **Aplicación de bienestar general — no es un dispositivo médico certificado ni evaluado.** Según nuestra propia evaluación, Lumen Health está destinada únicamente al bienestar general y a fines informativos personales. No es un dispositivo médico certificado, autorizado ni evaluado, no está pensada para diagnosticar, tratar, curar ni prevenir ninguna afección y nunca sustituye el criterio de un profesional sanitario cualificado. Consulta [DISCLAIMER.md](DISCLAIMER.md) para más detalles.

- **Asistente de IA integrado (opcional, desactivado por defecto):**
  - El modo predeterminado es **Sin conexión (reglas locales)** y realiza **cero** solicitudes de red.
  - Si activas explícitamente **BYOK en la nube** u **Ollama local (loopback)**, el asistente se identifica claramente como **IA automatizada — no es un humano ni un profesional clínico** (Ley de IA de la UE, Art. 50).
  - HTTP en claro solo se admite en **loopback** (`localhost` / `127.0.0.1`, p. ej., servidor local o `adb reverse tcp:11434 tcp:11434`) en la variante `github`. Los servidores remotos requieren HTTPS. La variante `play` es estrictamente HTTPS-only sin excepciones en claro.
  - Los resúmenes salientes aplican **eliminación de identificadores directos / minimización de datos** (sin nombres, correos, fechas, marcas de tiempo sin procesar, GPS ni IDs de Health Connect). **No es anonimización legal** cuando usas una clave API personal en la nube, porque tu clave API y tu dirección IP vinculan las solicitudes con tu cuenta del proveedor. Las respuestas de texto libre omiten este filtrado y se envían directamente al punto de conexión configurado.
  - Las respuestas de IA pueden ser inexactas y nunca constituyen asesoramiento médico.
- **Desarrollo asistido por IA:**
  - Este repositorio fue desarrollado con asistencia de código de IA (**Gemini / Antigravity** — ~99 % del código, pruebas y documentación), y dirigido, revisado, probado en hardware Android real y publicado por el mantenedor.

---

## Características principales

- **Sincronización Health Connect de solo lectura:** Permisos granulares para frecuencia cardíaca, FC en reposo, sesiones y fases de sueño, pasos, ejercicio, SpO₂, presión arterial e hidratación opcional (`HydrationRecord`). Degradación limpia ante permisos parciales.
- **Almacenamiento local cifrado:** **Room + SQLCipher `4.22.0` (AES-256, alineado a páginas ELF de 16 KB)** con una contraseña aleatoria de 256 bits envuelta por una clave no exportable de **Android Keystore (`AES/GCM/NoPadding`)**.
- **Cero telemetría y exclusión de copias de seguridad:** Sin servidores del desarrollador, cuentas, analíticas, Crashlytics ni SDKs publicitarios. `android:allowBackup="false"`, `backup_rules.xml` y `data_extraction_rules.xml` excluyen `root`, `file`, `database` y `sharedpref` de copias en la nube y transferencias entre dispositivos (Android 12+).
- **Seguridad del dispositivo:** **Bloqueo biométrico / credencial del dispositivo** opcional, **bloqueo de capturas (`FLAG_SECURE`)**, registros de fallos locales depurados (`filesDir/crashes/`) y confirmación local **18+** sin recopilación de identidad al iniciar.
- **Unidades Métrico (SI) / Imperial (US):** Cambio instantáneo (`ml`/`fl oz`, `kg`/`lbs`, `cm`/`ft & in`, `km`/`mi`, `°C`/`°F`) manteniendo almacenamiento estrictamente en SI dentro de Room.
- **FC en reposo derivada (P10) y referencias de 14 días:** Calcula la FC en reposo usando el percentil 10 inferior de muestras válidas durante el sueño (≥20 muestras) cuando no hay valor reportado. Incluye calibración inicial (`Calibrando X/3`), hojas transparentes «¿Cómo se calcula?» y una fórmula de **Carga diaria (0–100)** invariante a la frecuencia de muestreo.
- **Inteligencia de bienestar:** **Sueño recomendado / Deuda** dinámico, **Puntos cardio sem.** (ventana móvil de 7 días) y **Diario de hábitos** cifrado.
- **Hidratación y Nutrición:** Registro local de agua y comidas con calculadora determinista **Mifflin-St Jeor (TMB/TDEE y macros)** con límites de seguridad no clínicos (`max(TMB, 1.200 / 1.500 kcal)` y déficit máximo del 25 %) y opción **Ocultar objetivos de calorías y peso**.
- **Widgets de Jetpack Glance:** Tres widgets con estética Lavanda (**Recuperación**, **Agua rápida** y **Resumen diario**) con privacidad ante bloqueo de app, textos localizados, vistas previas XML e imágenes estáticas para el launcher.
- **Localización instantánea:** Cambio inmediato sin reiniciar entre **English (`EN`)**, **Français (`FR`)**, **Español (`ES`)** y **Deutsch (`DE`)**.
- **Portabilidad, copia ZIP cifrada y modo demo:** Exporta y restaura archivos **`.zip` AES-256** protegidos por contraseña (más JSON/CSV sin cifrar con aviso explícito), borra todos los datos/claves en un toque o activa el **Modo demo** en memoria.

---

## Arquitectura

```mermaid
flowchart LR
    HC["Health Connect\n(solo lectura)"] --> REPO["Repositorio y lógica de dominio\n(puntuación determinista)"]
    REPO --> DB["Room + SQLCipher cifrado\n(AES-256 / Android Keystore)"]
    DB --> UI["UI Jetpack Compose"]
    DB --> W["Widgets Glance"]
    DB --> AI["Ollama local o IA BYOK\n(opcional)"]
```

---

## Verificación y pruebas (`v1.4.3`)

- **Pruebas unitarias:** `85/85` aprobadas (`22` suites, `0` fallos, `0` errores, `0` omitidas) mediante `./gradlew testGithubDebugUnitTest`.
- **Firma release verificada:** Tanto el APK `githubRelease` como el AAB `playRelease` están reducidos con R8, firmados y verificados con `apksigner verify --print-certs` y `jarsigner -verify`.
- **Alineación ELF de 16 KB:** Verificada con `zipalign -c -P 16 -v 4` (compatible con Android 15+).
- **Metadatos limpios para F-Droid:** `dependenciesInfo` de Gradle está desactivado (`includeInApk = false`, `includeInBundle = false`), con `0` entradas de metadatos de dependencias en APK y AAB.

---

## Limitaciones conocidas

- **Solo almacenamiento local:** Sin sincronización automática en la nube. Las copias y migraciones dependen de exportar/restaurar manualmente archivos **`.zip` AES-256** protegidos por contraseña.
- **Requiere Health Connect:** La lectura biométrica depende de Health Connect en Android y apps o wearables compatibles.
- **Calibración de referencias:** Las referencias móviles de 14 días y estimaciones de recuperación necesitan al menos 3 días de datos sincronizados (`Calibrando X/3`) para estabilizarse (arranque en frío).
- **Solo estimaciones de bienestar general:** Las puntuaciones y objetivos son informativos — no es un dispositivo médico certificado ni evaluado.
- **La IA en la nube BYOK opcional no es anónima:** Los proveedores externos reciben datos minimizados junto con tu clave API y tu dirección IP. Usa el modo **Reglas locales** u **Ollama en loopback** para cero transmisión externa.

---

## Compilar desde el código fuente

### Requisitos previos
- JDK 17+ (o el JBR incluido en Android Studio)
- Android SDK con plataforma API 37 y Build Tools `36.0.0`

### Ejecutar pruebas y compilar artefactos Release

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

### Instalar en un dispositivo físico
```bash
adb install -r "app/build/outputs/apk/github/release/app-github-release.apk"
```

### Firma de versión Release
La firma release lee credenciales desde un archivo `keystore.properties` no versionado o variables de entorno (`PULSEVAULT_KEYSTORE_PATH`, `PULSEVAULT_KEYSTORE_PASSWORD`, `PULSEVAULT_KEY_ALIAS`, `PULSEVAULT_KEY_PASSWORD`). Si no están presentes, `assembleGithubRelease` / `bundlePlayRelease` generan artefactos sin firmar reducidos con R8.

---

## Documentación y avisos legales

- [LICENSE](LICENSE) — Licencia MIT (solo código fuente)
- [NOTICE](NOTICE) — Avisos de terceros (SQLCipher BSD-3, OpenSSL, SQLite, Apache-2.0) y aviso de marca
- [DISCLAIMER.md](DISCLAIMER.md) — Descargos de bienestar no médico (EN / FR, *Loi Toubon*) y cláusula europea de salvaguardia civil
- [PRIVACY.md](PRIVACY.md) — Política de privacidad local, compromiso Limited Use de Health Connect y avisos BYOK (EN / FR) · HTML estático: [docs/privacy.html](docs/privacy.html)
- [SECURITY.md](SECURITY.md) — Modelo de amenazas, versiones soportadas, reporte privado de vulnerabilidades y aviso CRA
- [CONTRIBUTING.md](CONTRIBUTING.md) — Guía de contribución, convenciones y envíos prohibidos

---

## Créditos

- **Inspiración de interfaz:** Concepto original Lavender Home/Health de **`@uiux.adom`** en Instagram — reimplementado de forma independiente en Jetpack Compose.
- **Bibliotecas principales:** Kotlin, Jetpack Compose (Material 3), AndroidX Room & SQLite KTX, SQLCipher for Android (`net.zetetic:sqlcipher-android`), AndroidX Health Connect, AndroidX Glance y AndroidX Biometric.
