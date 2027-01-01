# Retain readable file names and line numbers in sanitized local crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Entry-point Android components & Health Connect rationale activity
-keep class com.pulsevault.app.PulseVaultApplication { *; }
-keep class com.pulsevault.app.MainActivity { *; }
-keep class com.pulsevault.app.ui.PermissionsRationaleActivity { *; }

# SQLCipher native JNI bindings
-keep class net.zetetic.** { *; }
-keep class net.sqlcipher.** { *; }
-dontwarn net.zetetic.**
-dontwarn net.sqlcipher.**

# Room database, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.pulsevault.app.data.local.** { *; }

# Health Connect client & platform IPC records
-keep class androidx.health.connect.client.** { *; }
-keep class androidx.health.platform.client.** { *; }
-dontwarn androidx.health.connect.**
-dontwarn androidx.health.platform.**

# Activity Result APIs & Health Connect PermissionController
-keep class androidx.activity.result.** { *; }
-keep class androidx.health.connect.client.PermissionController { *; }

# Zip4j (AES-256 encrypted ZIP backup/restore)
-dontwarn net.lingala.zip4j.**

# Domain models & data-minimized AI payloads (safe under shrinking)
-keep class com.pulsevault.app.model.** { *; }
-keep class com.pulsevault.app.domain.ai.AnonymizedBiometricPayload { *; }
-keep class com.pulsevault.app.widget.** { *; }

# Strip verbose/debug/info Logcat calls in release builds so health metrics never hit logcat
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static boolean isLoggable(java.lang.String, int);
}
