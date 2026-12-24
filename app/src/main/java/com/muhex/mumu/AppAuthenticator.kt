package com.muhex.mumu

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Clean Kotlin version of the Authenticator.
 * Uses lambdas instead of heavy interfaces.
 */
class AppAuthenticator(private val context: Context) {

    private val executor = ContextCompat.getMainExecutor(context)

    fun authenticate(onResult: (Boolean) -> Unit) {
        val manager = BiometricManager.from(context)

        // Define what kind of auth we accept (Biometric + Device PIN/Pattern)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(false)
            return
        }

        val activity = context as? FragmentActivity
        if (activity == null) {
            onResult(false)
            return
        }

        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }

                override fun onAuthenticationFailed() {
                    // Non-terminal: BiometricPrompt remains open so the user can retry.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock App")
            .setSubtitle("Authenticate to continue")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }
}
