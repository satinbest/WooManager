package com.example.core.security

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

enum class BiometricStatus {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE,
}

object BiometricLockHelper {
    private val ignoredErrorCodes = setOf(
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED,
    )

    fun checkStatus(context: Context): BiometricStatus {
        val manager = BiometricManager.from(context)
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            // On API 26-29, check BIOMETRIC_WEAK or fallback to DEVICE_CREDENTIAL separately
            val weak = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (weak == BiometricManager.BIOMETRIC_SUCCESS) {
                weak
            } else {
                @Suppress("DEPRECATION")
                manager.canAuthenticate()
            }
        }
        return when (result) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NONE_ENROLLED
            else -> BiometricStatus.UNAVAILABLE
        }
    }

    fun canAuthenticate(context: Context): Boolean = checkStatus(context) == BiometricStatus.AVAILABLE

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return null
    }

    fun authenticate(
        activity: FragmentActivity,
        isFa: Boolean = true,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode in ignoredErrorCodes) return
                    val msg = when (errorCode) {
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                            if (isFa) "تعداد تلاش‌های ناموفق زیاد است. چند لحظه صبر کنید یا با رمز دستگاه باز کنید."
                            else "Too many failed attempts. Please wait or use device credentials."
                        BiometricPrompt.ERROR_NO_BIOMETRICS ->
                            if (isFa) "هیچ اثر انگشتی در تنظیمات گوشی ثبت نشده است."
                            else "No fingerprint enrolled in device settings."
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ->
                            if (isFa) "قفل صفحه (رمز/الگو/اثر انگشت) روی دستگاه تنظیم نشده است."
                            else "No device lock screen configured."
                        else -> errString.toString().ifBlank {
                            if (isFa) "احراز هویت انجام نشد." else "Authentication failed."
                        }
                    }
                    onError(msg)
                }
            },
        )

        val title = activity.getString(R.string.biometric_prompt_title)
        val subtitle = activity.getString(R.string.biometric_prompt_subtitle)
        val negative = activity.getString(R.string.biometric_prompt_negative)

        val promptInfo = try {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                // On API 26-29, combining BIOMETRIC_WEAK | DEVICE_CREDENTIAL throws on androidx.biometric:1.1.0;
                // setDeviceCredentialAllowed(true) is the official compatible path.
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            builder.build()
        } catch (_: IllegalArgumentException) {
            // Safe fallback for devices where device-credential + biometric cannot be combined
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText(negative)
                .build()
        }

        try {
            prompt.authenticate(promptInfo)
        } catch (t: Exception) {
            onError(
                t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "خطا در اجرای پنجره اثر انگشت." else "Failed to launch biometric prompt."
            )
        }
    }
}

