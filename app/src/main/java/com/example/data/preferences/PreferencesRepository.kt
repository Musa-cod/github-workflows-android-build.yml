package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.CryptoService
import com.example.security.EncryptedPayload
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "inkvault_user_preferences")

/**
 * Manages user preferences in Jetpack DataStore and secures sensitive credentials
 * (App lock password hash, encrypted Gemini API key, encrypted backup password).
 */
@Singleton
class PreferencesRepository @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val crypto: CryptoService,
) {
  private val dataStore = context.userPreferencesDataStore

  val preferencesFlow: Flow<UserPreferences> =
    dataStore.data.map { prefs ->
      UserPreferences(
        themeMode =
          runCatching { ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM),
        colorTheme =
          runCatching {
              AppColorTheme.valueOf(prefs[KEY_COLOR_THEME] ?: AppColorTheme.MIDNIGHT_INK.name)
            }
            .getOrDefault(AppColorTheme.MIDNIGHT_INK),
        customColorArgb = prefs[KEY_CUSTOM_COLOR] ?: 0xFF1B263B.toInt(),
        useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
        fontChoice =
          runCatching {
              AppFontChoice.valueOf(prefs[KEY_FONT_CHOICE] ?: AppFontChoice.PLUS_JAKARTA_SANS.name)
            }
            .getOrDefault(AppFontChoice.PLUS_JAKARTA_SANS),
        fontSizeSp = (prefs[KEY_FONT_SIZE] ?: 16f).coerceIn(12f, 28f),
        lineSpacingMultiplier = (prefs[KEY_LINE_SPACING] ?: 1.4f).coerceIn(1.0f, 2.2f),
        appLockEnabled = prefs[KEY_APP_LOCK_ENABLED] ?: false,
        biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
        autoLockSeconds = prefs[KEY_AUTO_LOCK_SECONDS] ?: 60,
        screenshotProtectionEnabled = prefs[KEY_SCREENSHOT_PROTECTION] ?: false,
        hasAppLockPin = !prefs[KEY_APP_LOCK_HASH].isNullOrBlank(),
        hasGeminiApiKey = !prefs[KEY_GEMINI_API_CIPHER].isNullOrBlank(),
        writingStyle =
          runCatching {
              WritingStyle.valueOf(prefs[KEY_WRITING_STYLE] ?: WritingStyle.PROFESSIONAL.name)
            }
            .getOrDefault(WritingStyle.PROFESSIONAL),
        languageTag = prefs[KEY_LANGUAGE_TAG] ?: "en",
        backupFrequency =
          runCatching {
              BackupFrequency.valueOf(prefs[KEY_BACKUP_FREQUENCY] ?: BackupFrequency.OFF.name)
            }
            .getOrDefault(BackupFrequency.OFF),
        maxKeptBackups = (prefs[KEY_MAX_BACKUPS] ?: 5).coerceIn(1, 50),
        lastBackupTimestamp = prefs[KEY_LAST_BACKUP_TS] ?: 0L,
        driveBackupFolderUri = prefs[KEY_DRIVE_FOLDER_URI],
        noteSortOrder =
          runCatching {
              NoteSortOrder.valueOf(prefs[KEY_SORT_ORDER] ?: NoteSortOrder.UPDATED_DESC.name)
            }
            .getOrDefault(NoteSortOrder.UPDATED_DESC),
        onboardingCompleted = prefs[KEY_ONBOARDING_DONE] ?: false,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { it[KEY_THEME_MODE] = mode.name }
  }

  suspend fun setColorTheme(theme: AppColorTheme) {
    dataStore.edit { it[KEY_COLOR_THEME] = theme.name }
  }

  suspend fun setCustomColor(argb: Int) {
    dataStore.edit {
      it[KEY_CUSTOM_COLOR] = argb
      it[KEY_COLOR_THEME] = AppColorTheme.CUSTOM.name
    }
  }

  suspend fun setUseDynamicColor(enabled: Boolean) {
    dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
  }

  suspend fun setFontChoice(font: AppFontChoice) {
    dataStore.edit { it[KEY_FONT_CHOICE] = font.name }
  }

  suspend fun setFontSizeSp(size: Float) {
    dataStore.edit { it[KEY_FONT_SIZE] = size.coerceIn(12f, 28f) }
  }

  suspend fun setLineSpacing(multiplier: Float) {
    dataStore.edit { it[KEY_LINE_SPACING] = multiplier.coerceIn(1.0f, 2.2f) }
  }

  suspend fun setAppLockPin(pinOrPassword: String) {
    val hashed = crypto.hashPassword(pinOrPassword.toCharArray())
    dataStore.edit {
      it[KEY_APP_LOCK_HASH] = hashed.hashBase64
      it[KEY_APP_LOCK_SALT] = hashed.saltBase64
      it[KEY_APP_LOCK_ENABLED] = true
    }
  }

  suspend fun verifyAppLockPin(candidate: String): Boolean {
    val prefs = dataStore.data.first()
    val hash = prefs[KEY_APP_LOCK_HASH] ?: return false
    val salt = prefs[KEY_APP_LOCK_SALT] ?: return false
    return crypto.verifyPassword(candidate.toCharArray(), hash, salt)
  }

  suspend fun setAppLockEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_APP_LOCK_ENABLED] = enabled }
  }

  suspend fun clearAppLock() {
    dataStore.edit {
      it[KEY_APP_LOCK_ENABLED] = false
      it[KEY_BIOMETRIC_ENABLED] = false
      it.remove(KEY_APP_LOCK_HASH)
      it.remove(KEY_APP_LOCK_SALT)
    }
  }

  suspend fun setBiometricEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
  }

  suspend fun setAutoLockSeconds(seconds: Int) {
    dataStore.edit { it[KEY_AUTO_LOCK_SECONDS] = seconds }
  }

  suspend fun setScreenshotProtection(enabled: Boolean) {
    dataStore.edit { it[KEY_SCREENSHOT_PROTECTION] = enabled }
  }

  suspend fun saveGeminiApiKey(rawKey: String) {
    val trimmed = rawKey.trim()
    if (trimmed.isEmpty()) {
      clearGeminiApiKey()
      return
    }
    val encrypted = crypto.encryptStringWithKeystore(trimmed)
    dataStore.edit {
      it[KEY_GEMINI_API_CIPHER] = encrypted.ciphertextBase64
      it[KEY_GEMINI_API_IV] = encrypted.ivBase64
    }
  }

  suspend fun getGeminiApiKey(): String? {
    val prefs = dataStore.data.first()
    val cipher = prefs[KEY_GEMINI_API_CIPHER] ?: return null
    val iv = prefs[KEY_GEMINI_API_IV] ?: return null
    return runCatching { crypto.decryptStringWithKeystore(EncryptedPayload(cipher, iv)) }.getOrNull()
  }

  suspend fun clearGeminiApiKey() {
    dataStore.edit {
      it.remove(KEY_GEMINI_API_CIPHER)
      it.remove(KEY_GEMINI_API_IV)
    }
  }

  suspend fun setWritingStyle(style: WritingStyle) {
    dataStore.edit { it[KEY_WRITING_STYLE] = style.name }
  }

  suspend fun setLanguageTag(tag: String) {
    dataStore.edit { it[KEY_LANGUAGE_TAG] = tag }
  }

  suspend fun setBackupConfig(frequency: BackupFrequency, maxKept: Int) {
    dataStore.edit {
      it[KEY_BACKUP_FREQUENCY] = frequency.name
      it[KEY_MAX_BACKUPS] = maxKept.coerceIn(1, 50)
    }
  }

  suspend fun saveAutoBackupPassword(password: String) {
    if (password.isEmpty()) {
      dataStore.edit {
        it.remove(KEY_AUTO_BACKUP_PW_CIPHER)
        it.remove(KEY_AUTO_BACKUP_PW_IV)
      }
      return
    }
    val encrypted = crypto.encryptStringWithKeystore(password)
    dataStore.edit {
      it[KEY_AUTO_BACKUP_PW_CIPHER] = encrypted.ciphertextBase64
      it[KEY_AUTO_BACKUP_PW_IV] = encrypted.ivBase64
    }
  }

  suspend fun getAutoBackupPassword(): String? {
    val prefs = dataStore.data.first()
    val cipher = prefs[KEY_AUTO_BACKUP_PW_CIPHER] ?: return null
    val iv = prefs[KEY_AUTO_BACKUP_PW_IV] ?: return null
    return runCatching { crypto.decryptStringWithKeystore(EncryptedPayload(cipher, iv)) }.getOrNull()
  }

  suspend fun recordBackupTimestamp(timestamp: Long) {
    dataStore.edit { it[KEY_LAST_BACKUP_TS] = timestamp }
  }

  suspend fun setDriveBackupFolderUri(uriString: String?) {
    dataStore.edit {
      if (uriString == null) it.remove(KEY_DRIVE_FOLDER_URI)
      else it[KEY_DRIVE_FOLDER_URI] = uriString
    }
  }

  suspend fun setNoteSortOrder(order: NoteSortOrder) {
    dataStore.edit { it[KEY_SORT_ORDER] = order.name }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    dataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
  }

  companion object {
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_COLOR_THEME = stringPreferencesKey("color_theme")
    private val KEY_CUSTOM_COLOR = intPreferencesKey("custom_color_argb")
    private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    private val KEY_FONT_CHOICE = stringPreferencesKey("font_choice")
    private val KEY_FONT_SIZE = floatPreferencesKey("font_size_sp")
    private val KEY_LINE_SPACING = floatPreferencesKey("line_spacing_mult")
    private val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
    private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    private val KEY_AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
    private val KEY_SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
    private val KEY_APP_LOCK_HASH = stringPreferencesKey("app_lock_hash")
    private val KEY_APP_LOCK_SALT = stringPreferencesKey("app_lock_salt")
    private val KEY_GEMINI_API_CIPHER = stringPreferencesKey("gemini_api_cipher")
    private val KEY_GEMINI_API_IV = stringPreferencesKey("gemini_api_iv")
    private val KEY_WRITING_STYLE = stringPreferencesKey("writing_style")
    private val KEY_LANGUAGE_TAG = stringPreferencesKey("language_tag")
    private val KEY_BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
    private val KEY_MAX_BACKUPS = intPreferencesKey("max_backups")
    private val KEY_LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
    private val KEY_AUTO_BACKUP_PW_CIPHER = stringPreferencesKey("auto_backup_pw_cipher")
    private val KEY_AUTO_BACKUP_PW_IV = stringPreferencesKey("auto_backup_pw_iv")
    private val KEY_DRIVE_FOLDER_URI = stringPreferencesKey("drive_folder_uri")
    private val KEY_SORT_ORDER = stringPreferencesKey("note_sort_order")
    private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
  }
}
