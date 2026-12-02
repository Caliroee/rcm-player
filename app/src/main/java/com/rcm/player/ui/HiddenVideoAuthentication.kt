package com.rcm.player.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import com.rcm.player.R

internal enum class HiddenAction { SHOW, ENABLE, DISABLE }

internal class HiddenVideoAuthentication(
    private val activity: ComponentActivity,
    private val onAuthenticated: (HiddenAction) -> Unit,
) {
    private var pending: HiddenAction? = null
    private var biometricSignal: CancellationSignal? = null
    private val credential = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val action = pending
        pending = null
        if (it.resultCode == Activity.RESULT_OK && action != null) onAuthenticated(action)
    }

    fun restore(state: Bundle?) {
        pending = HiddenAction.entries.firstOrNull { it.name == state?.getString(CredentialKey) }
    }

    fun save(state: Bundle) {
        if (biometricSignal == null) state.putString(CredentialKey, pending?.name)
    }

    fun cancel() {
        pending = null
        biometricSignal?.cancel()
        biometricSignal = null
    }

    fun request(action: HiddenAction) {
        if (pending != null) return
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceSecure != true) return unavailable()
        pending = action
        if (Build.VERSION.SDK_INT >= 30) promptBiometric() else confirmCredential(keyguard)
    }

    @RequiresApi(30)
    private fun promptBiometric() {
        val signal = CancellationSignal()
        biometricSignal = signal
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.hidden_auth_title))
            .setAllowedAuthenticators(authenticators)
            .build()
            .authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val action = pending.takeIf { biometricSignal === signal } ?: return
                    pending = null
                    biometricSignal = null
                    onAuthenticated(action)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (biometricSignal !== signal) return
                    pending = null
                    biometricSignal = null
                }
            })
    }

    @Suppress("DEPRECATION")
    private fun confirmCredential(keyguard: KeyguardManager) {
        val intent = keyguard.createConfirmDeviceCredentialIntent(activity.getString(R.string.hidden_auth_title), null)
        if (intent != null) {
            try {
                credential.launch(intent)
                return
            } catch (_: ActivityNotFoundException) {}
        }
        unavailable()
    }

    private fun unavailable() {
        pending = null
        Toast.makeText(activity, R.string.hidden_auth_unavailable, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val CredentialKey = "hidden_video_credential"
    }
}
