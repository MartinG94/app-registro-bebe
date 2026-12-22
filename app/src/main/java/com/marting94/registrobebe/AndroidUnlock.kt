package com.marting94.registrobebe

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/** Android owns the credential, its UI and the biometric templates. */
internal class AndroidUnlock(private val activity: FragmentActivity, private val access: AccessModel) :
    DefaultLifecycleObserver {
    private val keyguard = activity.getSystemService(KeyguardManager::class.java)
    private val power = activity.getSystemService(PowerManager::class.java)
    private val screenOn get() = power.isInteractive && !keyguard.isKeyguardLocked
    private val legacyCredential = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) accept() else access.failed(null)
    }

    // Reattach the callback after rotation without replaying a pending verification.
    private val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = accept()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (access.pending == null) return
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_CANCELED -> access.failed(null)
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT, BiometricPrompt.ERROR_HW_UNAVAILABLE,
                    BiometricPrompt.ERROR_NO_BIOMETRICS -> {
                        if (Build.VERSION.SDK_INT < 30) confirmLegacyCredential()
                        else access.failed(errString.toString())
                    }
                    else -> access.failed(errString.toString())
                }
            }
        })

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                val verifying = access.pending != null
                access.lock()
                if (verifying) prompt.cancelAuthentication()
            }
        }
    }

    override fun onCreate(owner: LifecycleOwner) {
        ContextCompat.registerReceiver(activity, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy(owner: LifecycleOwner) = activity.unregisterReceiver(screenReceiver)

    override fun onStart(owner: LifecycleOwner) {
        access.start(keyguard.isDeviceSecure)
        if (!screenOn) access.lock()
    }

    override fun onResume(owner: LifecycleOwner) {
        if (access.offerUnlock && !access.session.unlocked && screenOn) request(Verification.Open)
    }

    override fun onStop(owner: LifecycleOwner) {
        if (!activity.isChangingConfigurations) access.stop()
    }

    fun request(request: Verification) {
        if (!access.begin(request)) return
        runCatching {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Registro Bebé")
                .setSubtitle(if (request is Verification.Open) "Desbloqueá el diario" else "Confirmá el cambio de seguridad")
            if (Build.VERSION.SDK_INT >= 30) {
                builder.setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            } else {
                if (BiometricManager.from(activity).canAuthenticate(BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
                    confirmLegacyCredential()
                    return
                }
                builder.setAllowedAuthenticators(BIOMETRIC_STRONG).setNegativeButtonText("Usar clave del celular")
            }
            prompt.authenticate(builder.build())
        }.onFailure { access.failed("No se pudo iniciar la verificación de Android. Volvé a intentar.") }
    }

    // Android 8–10 need a separate system prompt for PIN, pattern or password.
    @Suppress("DEPRECATION")
    private fun confirmLegacyCredential() {
        runCatching {
            val intent = checkNotNull(keyguard.createConfirmDeviceCredentialIntent("Registro Bebé", "Verificá tu identidad"))
            legacyCredential.launch(intent)
        }.onFailure { access.failed("Revisá el bloqueo de pantalla en los ajustes de Android.") }
    }

    private fun accept() {
        if (screenOn && keyguard.isDeviceSecure) access.verified() else access.lock()
    }
}
