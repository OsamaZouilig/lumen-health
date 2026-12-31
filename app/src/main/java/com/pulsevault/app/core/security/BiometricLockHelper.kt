package com.pulsevault.app.core.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Helper around [BiometricPrompt] supporting biometric + device credential lock
 * on Android 8.0+ (API 26+).
 */
object BiometricLockHelper {

    fun canAuthenticate(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            BiometricManager.from(context).canAuthenticate(authenticators) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } else {
            val bioOk = BiometricManager.from(context).canAuthenticate() ==
                BiometricManager.BIOMETRIC_SUCCESS
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            bioOk || (keyguard?.isDeviceSecure == true)
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock Lumen Health",
        subtitle: String = "Verify your identity to view local wellness data",
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (!canAuthenticate(activity)) {
            onFailure("No screen lock or biometric enrolled on this device.")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onFailure(errString.toString())
            }

            override fun onAuthenticationFailed() {
                // Keep prompt open for retry.
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            infoBuilder.setDeviceCredentialAllowed(true)
        }

        try {
            prompt.authenticate(infoBuilder.build())
        } catch (e: Exception) {
            onFailure(e.message ?: "Unable to show authentication prompt.")
        }
    }
}
