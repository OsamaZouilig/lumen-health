package com.pulsevault.app.data.healthconnect

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.health.connect.client.HealthConnectClient

object HealthConnectIntents {
    private const val ACTION_MANAGE_HEALTH_PERMISSIONS_PLATFORM =
        "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"

    /**
     * Safely launches Health Connect permission management with a strict fallback chain
     * designed to prevent crashes on Android 14+ OEM skins (including Honor MagicOS):
     * 1. ACTION_MANAGE_HEALTH_PERMISSIONS with EXTRA_PACKAGE_NAME (API 34+)
     * 2. HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS
     * 3. Settings.ACTION_APPLICATION_DETAILS_SETTINGS
     * Returns [Result.failure] if every candidate fails so the UI can show a snackbar.
     */
    fun launchManagePermissions(context: Context): Result<Unit> {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                add(
                    Intent(ACTION_MANAGE_HEALTH_PERMISSIONS_PLATFORM).apply {
                        putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
                    }
                )
            }
            add(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
            add(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            )
        }

        var lastError: Throwable? = null
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return Result.success(Unit)
            } catch (e: ActivityNotFoundException) {
                lastError = e
            } catch (e: SecurityException) {
                lastError = e
            } catch (e: Exception) {
                lastError = e
            }
        }

        return Result.failure(
            lastError ?: IllegalStateException("No settings activity available on this device.")
        )
    }

    /**
     * Safely opens the Play Store page for Health Connect, falling back to [launchManagePermissions].
     */
    fun launchProviderUpdate(context: Context): Result<Unit> {
        val encodedOnboarding = Uri.encode("healthconnect://onboarding")
        val marketIntent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(
                "market://details?id=${HealthConnectManager.PROVIDER_PACKAGE_NAME}&url=$encodedOnboarding"
            )
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
        }
        return try {
            context.startActivity(marketIntent)
            Result.success(Unit)
        } catch (_: Exception) {
            launchManagePermissions(context)
        }
    }

    /**
     * Checks at runtime whether the installed APK declares [Manifest.permission.INTERNET].
     */
    fun isInternetPermissionDeclared(context: Context): Boolean {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_PERMISSIONS
                )
            }
            packageInfo.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
        } catch (_: Exception) {
            false
        }
    }
}
