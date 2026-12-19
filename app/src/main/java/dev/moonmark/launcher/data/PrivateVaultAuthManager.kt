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
 * Respects OS biometric lockout instead of bypassing it, and tracks a cancellable signal.
 */
object PrivateVaultAuthManager {

    private var activeSignal: CancellationSignal? = null

    fun cancelActive() {
        runCatching { activeSignal?.cancel() }
        activeSignal = null
    }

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
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isDeviceSecure == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return true
        }
        return false
    }

    fun authenticate(
        activity: Activity,
        hasVaultPin: Boolean,
        onAuthenticated: () -> Unit,
        onFallbackToVaultPin: () -> Unit,
        onLockedOut: (String) -> Unit = {},
        onAuthError: (String) -> Unit = {}
    ) {
        cancelActive()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !canUseNativeBiometricOrDeviceLock(activity)) {
            onFallbackToVaultPin()
            return
        }

        val signal = CancellationSignal()
        activeSignal = signal
        runCatching {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle("MOONMARK // PRIVATE VAULT")
                .setSubtitle("Verify identity to open hidden apps")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }

            val prompt = builder.build()
            prompt.authenticate(
                signal,
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        if (activeSignal === signal) activeSignal = null
                        onAuthenticated()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (activeSignal === signal) activeSignal = null
                        val errMsg = errString?.toString()?.takeIf { it.isNotBlank() }
                        when (errorCode) {
                            BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                            BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> Unit
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> {
                                onLockedOut(errMsg ?: "BIOMETRIC LOCKOUT")
                            }
                            BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
                            BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                            BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL -> {
                                onFallbackToVaultPin()
                            }
                            else -> {
                                // Only fall back to PIN when a PIN is actually configured;
                                // never allow a timeout/error to bypass biometrics into PIN setup.
                                if (hasVaultPin) {
                                    onFallbackToVaultPin()
                                } else {
                                    onAuthError(errMsg ?: "BIOMETRIC AUTH REQUIRED // RETRY")
                                }
                            }
                        }
                    }
                }
            )
        }.onFailure {
            if (activeSignal === signal) activeSignal = null
            if (hasVaultPin) {
                onFallbackToVaultPin()
            } else {
                onAuthError("BIOMETRIC AUTH UNAVAILABLE // RETRY")
            }
        }
    }
}
