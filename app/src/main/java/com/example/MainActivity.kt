package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.BiometricAuthHelper
import com.example.data.preferences.AppPreferencesRepository
import com.example.ui.RoutaApp
import com.example.ui.RoutaViewModel
import com.example.ui.screens.LockScreen
import com.example.ui.screens.PrivacyCoverOverlay
import com.example.ui.theme.RoutaTheme
import java.util.Locale

class MainActivity : FragmentActivity() {

    private val viewModel: RoutaViewModel by viewModels {
        val container = (application as RoutaApplication).container
        RoutaViewModel.Factory(
            accountRepository = container.accountRepository,
            preferencesRepository = container.preferencesRepository
        )
    }

    private var isLocked by mutableStateOf(false)
    private var showPrivacyCover by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var lastBackgroundTimestamp by mutableLongStateOf(0L)
    private var hasInitializedLock by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        val tag = AppPreferencesRepository.readCachedLanguageTag(newBase)
        if (tag.isNotEmpty()) {
            val locale = Locale.forLanguageTag(tag)
            Locale.setDefault(locale)
            val config = Configuration(newBase.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            super.attachBaseContext(newBase.createConfigurationContext(config))
        } else {
            super.attachBaseContext(newBase)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val clipboardHelper = (application as RoutaApplication).container.clipboardHelper

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            // Disable screenshot blocking in debug/development builds only; enforce in production
            LaunchedEffect(settings.screenshotProtection) {
                if (!BuildConfig.DEBUG && settings.screenshotProtection) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Initialize lock gate once settings are loaded if App Lock is enabled
            LaunchedEffect(settings.appLockEnabled) {
                if (!hasInitializedLock && settings.appLockEnabled) {
                    hasInitializedLock = true
                    if (BiometricAuthHelper.canAuthenticate(this@MainActivity, true)) {
                        isLocked = true
                        promptUnlock(settings.biometricEnabled)
                    }
                } else if (!settings.appLockEnabled) {
                    isLocked = false
                }
            }

            RoutaTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                accentPreset = settings.accentPreset
            ) {
                when {
                    isLocked -> {
                        LockScreen(
                            errorMessage = lockError,
                            onUnlockClick = { promptUnlock(settings.biometricEnabled) }
                        )
                    }
                    showPrivacyCover && settings.hideCodesInBackground -> {
                        PrivacyCoverOverlay()
                    }
                    else -> {
                        RoutaApp(
                            viewModel = viewModel,
                            clipboardHelper = clipboardHelper,
                            onLanguageSelected = { _ ->
                                recreate()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val settings = viewModel.settings.value
        if (settings.hideCodesInBackground) {
            showPrivacyCover = true
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        showPrivacyCover = false
        val settings = viewModel.settings.value
        if (settings.appLockEnabled && !isLocked && lastBackgroundTimestamp > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - lastBackgroundTimestamp) / 1000L
            if (elapsedSeconds >= settings.lockTimeoutSeconds) {
                if (BiometricAuthHelper.canAuthenticate(this, true)) {
                    isLocked = true
                    promptUnlock(settings.biometricEnabled)
                }
            }
        }
    }

    private fun promptUnlock(preferBiometric: Boolean) {
        lockError = null
        BiometricAuthHelper.authenticate(
            activity = this,
            title = getString(R.string.biometric_prompt_title),
            subtitle = getString(R.string.biometric_prompt_subtitle),
            cancelLabel = getString(R.string.action_cancel),
            preferBiometric = preferBiometric,
            onSuccess = {
                isLocked = false
                lockError = null
            },
            onError = { _ ->
                lockError = getString(R.string.lock_error_cancelled)
            }
        )
    }
}
