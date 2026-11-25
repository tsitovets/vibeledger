package com.vibeledger

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeledger.data.LedgerDatabase
import com.vibeledger.data.TransactionRepository
import com.vibeledger.diagnostics.OfflineErrorLogger
import com.vibeledger.i18n.AppLanguage
import com.vibeledger.i18n.AppLanguageManager
import com.vibeledger.security.AppLockManager
import com.vibeledger.security.BiometricAuthHelper
import com.vibeledger.security.BiometricAvailability
import com.vibeledger.ui.LedgerViewModel
import com.vibeledger.ui.VibeLedgerApp
import com.vibeledger.ui.theme.AppTheme
import com.vibeledger.ui.theme.AppThemeManager
import com.vibeledger.ui.theme.VibeLedgerTheme

class MainActivity : FragmentActivity() {

    private lateinit var appLockManager: AppLockManager
    private var biometricAvailability by mutableStateOf(BiometricAvailability.UNAVAILABLE)
    private var biometricStatusMessage by mutableStateOf<String?>(null)
    private var currentTheme by mutableStateOf(AppTheme.STANDARD)
    private var isBiometricPromptRunning = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )

        appLockManager = AppLockManager.getInstance(applicationContext)
        updateWindowSecurityFlag(appLockManager.hasPassword())
        biometricAvailability = BiometricAuthHelper.getAvailability(this)
        val currentLanguage = AppLanguageManager.getLanguage(this)
        currentTheme = AppThemeManager.getTheme(this)

        val database = LedgerDatabase.getInstance(applicationContext)
        val repository = TransactionRepository(
            transactionDao = database.transactionDao(),
            customCategoryDao = database.customCategoryDao(),
            hiddenCategoryDao = database.hiddenCategoryDao(),
            categoryOverrideDao = database.categoryOverrideDao(),
            database = database,
        )

        setContent {
            val lockState by appLockManager.state.collectAsStateWithLifecycle()
            LaunchedEffect(lockState.isPasswordSet) {
                updateWindowSecurityFlag(lockState.isPasswordSet)
            }

            VibeLedgerTheme(appTheme = currentTheme) {
                val ledgerViewModel: LedgerViewModel = viewModel(
                    factory = LedgerViewModel.provideFactory(repository),
                )
                VibeLedgerApp(
                    viewModel = ledgerViewModel,
                    appLockManager = appLockManager,
                    biometricAvailability = biometricAvailability,
                    biometricStatusMessage = biometricStatusMessage,
                    onRequestBiometricPrompt = ::launchBiometricPrompt,
                    currentLanguage = currentLanguage,
                    onChangeLanguage = ::changeAppLanguage,
                    currentTheme = currentTheme,
                    onChangeTheme = ::changeAppTheme,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLockManager.onAppForegrounded()
        biometricAvailability = BiometricAuthHelper.getAvailability(this)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isBiometricPromptRunning) {
            appLockManager.onAppBackgrounded()
        }
    }

    private fun updateWindowSecurityFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun changeAppLanguage(language: AppLanguage) {
        if (AppLanguageManager.getLanguage(this) == language) return
        AppLanguageManager.setLanguage(this, language)
        appLockManager.suppressNextAutoLock()
        recreate()
    }

    private fun changeAppTheme(theme: AppTheme) {
        if (currentTheme == theme) return
        currentTheme = theme
        AppThemeManager.setTheme(this, theme)
    }

    private fun launchBiometricPrompt() {
        if (isBiometricPromptRunning) return
        if (BiometricAuthHelper.getAvailability(this) != BiometricAvailability.AVAILABLE) return

        isBiometricPromptRunning = true
        biometricStatusMessage = null
        appLockManager.suppressNextAutoLock()

        BiometricAuthHelper.authenticate(
            activity = this,
            title = getString(R.string.biometric_prompt_title),
            subtitle = getString(R.string.biometric_prompt_subtitle),
            negativeButtonText = getString(R.string.biometric_prompt_negative),
            onSuccess = {
                isBiometricPromptRunning = false
                appLockManager.clearAutoLockSuppression()
                biometricStatusMessage = null
                appLockManager.unlockWithBiometrics()
            },
            onFallbackToPassword = {
                isBiometricPromptRunning = false
                appLockManager.clearAutoLockSuppression()
            },
            onKeyInvalidated = {
                isBiometricPromptRunning = false
                appLockManager.clearAutoLockSuppression()
                appLockManager.setBiometricEnabled(false)
                biometricStatusMessage = getString(R.string.biometric_invalidated_message)
            },
            onCryptoError = {
                isBiometricPromptRunning = false
                appLockManager.clearAutoLockSuppression()
                OfflineErrorLogger.logError(
                    this,
                    "BiometricAuth",
                    IllegalStateException("Biometric Keystore crypto verification failed"),
                )
                biometricStatusMessage = getString(R.string.biometric_crypto_error)
            },
            onError = { errorMessage ->
                isBiometricPromptRunning = false
                appLockManager.clearAutoLockSuppression()
                OfflineErrorLogger.logError(
                    this,
                    "BiometricAuth",
                    IllegalStateException("Biometric prompt error: $errorMessage"),
                )
                biometricStatusMessage = errorMessage
            },
        )
    }
}
