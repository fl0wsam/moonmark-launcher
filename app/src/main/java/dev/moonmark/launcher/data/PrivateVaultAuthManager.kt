package dev.moonmark.launcher.data

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Dependency-free native Android biometric / device-credential authenticator for the Private Vault.
 * Automatically falls back to MOONMARK's built-in 4-digit retro Vault PIN on devices or emulators
 * without biometrics or a lock screen configured.
 */
object PrivateVaultAuthManager {

    fun canUseNativeBiometricOrDeviceLock(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
            if (bm != null) {
                val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if (bm.canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) {
                    return true
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (km?.isDeviceSecure == true) return true
        }
        return false
    }

    fun authenticate(
        activity: Activity,
        onAuthenticated: () -> Unit,
        onFallbackToVaultPin: () -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !canUseNativeBiometricOrDeviceLock(activity)) {
            onFallbackToVaultPin()
            return
        }

        runCatching {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle("MOONMARK // PRIVATE VAULT")
                .setSubtitle("Verify identity to open hidden apps")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            } else {
                builder.setNegativeButton(
                    "USE VAULT PIN",
                    activity.mainExecutor
                ) { _, _ -> onFallbackToVaultPin() }
            }

            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onAuthenticated()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onFallbackToVaultPin()
                        }
                    }
                }
            )
        }.onFailure {
            onFallbackToVaultPin()
        }
    }
}
