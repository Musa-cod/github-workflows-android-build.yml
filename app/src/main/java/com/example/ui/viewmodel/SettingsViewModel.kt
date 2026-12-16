package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupManager
import com.example.backup.BackupRecord
import com.example.backup.BackupScheduler
import com.example.data.preferences.AppColorTheme
import com.example.data.preferences.AppFontChoice
import com.example.data.preferences.BackupFrequency
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.WritingStyle
import com.example.data.repository.NoteRepository
import com.example.export.DocumentImporter
import com.example.localization.AppLocaleManager
import com.example.security.InputSanitizer
import com.example.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val preferencesRepository: PreferencesRepository,
  private val backupManager: BackupManager,
  private val backupScheduler: BackupScheduler,
  private val documentImporter: DocumentImporter,
  private val noteRepository: NoteRepository,
  private val widgetUpdater: WidgetUpdater,
) : ViewModel() {

  val preferences: StateFlow<UserPreferences> =
    preferencesRepository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = UserPreferences(),
    )

  private val _localBackups = MutableStateFlow<List<BackupRecord>>(emptyList())
  val localBackups: StateFlow<List<BackupRecord>> = _localBackups.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  init {
    refreshLocalBackups()
  }

  fun refreshLocalBackups() {
    _localBackups.value = backupManager.listLocalBackups()
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
    preferencesRepository.setThemeMode(mode)
  }

  fun setColorTheme(theme: AppColorTheme) = viewModelScope.launch {
    preferencesRepository.setColorTheme(theme)
  }

  fun setCustomColor(argb: Int) = viewModelScope.launch {
    preferencesRepository.setCustomColor(argb)
  }

  fun setDynamicColor(enabled: Boolean) = viewModelScope.launch {
    preferencesRepository.setUseDynamicColor(enabled)
  }

  fun setFontChoice(font: AppFontChoice) = viewModelScope.launch {
    preferencesRepository.setFontChoice(font)
  }

  fun setFontSize(sizeSp: Float) = viewModelScope.launch {
    preferencesRepository.setFontSizeSp(sizeSp)
  }

  fun setLineSpacing(multiplier: Float) = viewModelScope.launch {
    preferencesRepository.setLineSpacing(multiplier)
  }

  fun setLanguage(tag: String) = viewModelScope.launch {
    preferencesRepository.setLanguageTag(tag)
    AppLocaleManager.applyLanguage(tag)
  }

  fun setAppLockPin(pin: String) = viewModelScope.launch {
    if (pin.length < 4) {
      _statusBanner.value = "PIN/Password must be at least 4 characters."
      return@launch
    }
    preferencesRepository.setAppLockPin(pin)
    _statusBanner.value = "App lock enabled."
  }

  fun disableAppLock() = viewModelScope.launch {
    preferencesRepository.clearAppLock()
    _statusBanner.value = "App lock disabled."
  }

  fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
    preferencesRepository.setBiometricEnabled(enabled)
  }

  fun setAutoLockSeconds(seconds: Int) = viewModelScope.launch {
    preferencesRepository.setAutoLockSeconds(seconds)
  }

  fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch {
    preferencesRepository.setScreenshotProtection(enabled)
  }

  fun saveGeminiApiKey(rawKey: String) = viewModelScope.launch {
    val trimmed = rawKey.trim()
    if (trimmed.isEmpty()) {
      preferencesRepository.clearGeminiApiKey()
      _statusBanner.value = "Gemini API key removed."
      return@launch
    }
    if (!InputSanitizer.isValidGeminiApiKey(trimmed)) {
      _statusBanner.value = "Invalid API key format."
      return@launch
    }
    preferencesRepository.saveGeminiApiKey(trimmed)
    _statusBanner.value = "Gemini API key encrypted and saved."
  }

  fun setWritingStyle(style: WritingStyle) = viewModelScope.launch {
    preferencesRepository.setWritingStyle(style)
  }

  fun createLocalEncryptedBackup(password: String) = viewModelScope.launch {
    val result = backupManager.createEncryptedBackupToFile(password, preferences.value.maxKeptBackups)
    result.onSuccess { record ->
      preferencesRepository.recordBackupTimestamp(record.createdAt)
      refreshLocalBackups()
      _statusBanner.value = "Encrypted backup created: ${record.fileName}"
    }.onFailure { err ->
      _statusBanner.value = "Backup failed: ${err.localizedMessage}"
    }
  }

  fun exportBackupToCloudOrSafUri(password: String, uri: Uri) = viewModelScope.launch {
    val result = backupManager.createEncryptedBackupToUri(password, uri)
    result.onSuccess {
      preferencesRepository.recordBackupTimestamp(System.currentTimeMillis())
      _statusBanner.value = "Encrypted backup saved to selected cloud/Drive location."
    }.onFailure { err ->
      _statusBanner.value = "Cloud/SAF backup failed: ${err.localizedMessage}"
    }
  }

  fun restoreBackupFromUri(uri: Uri, password: String) = viewModelScope.launch {
    val result = backupManager.restoreFromEncryptedUri(uri, password)
    result.onSuccess { count ->
      widgetUpdater.refreshWidgets(context)
      _statusBanner.value = "Restored $count encrypted vault items. Restart app if needed."
    }.onFailure { err ->
      _statusBanner.value = "Restore failed: ${err.localizedMessage}"
    }
  }

  fun restoreBackupFromLocalFile(record: BackupRecord, password: String) = viewModelScope.launch {
    val result = backupManager.restoreFromLocalFile(record.file, password)
    result.onSuccess { count ->
      widgetUpdater.refreshWidgets(context)
      _statusBanner.value = "Restored $count items from ${record.fileName}."
    }.onFailure { err ->
      _statusBanner.value = "Restore failed: ${err.localizedMessage}"
    }
  }

  fun configureScheduledBackup(frequency: BackupFrequency, maxKept: Int, password: String?) =
    viewModelScope.launch {
      if (!password.isNullOrBlank()) {
        preferencesRepository.saveAutoBackupPassword(password)
      }
      preferencesRepository.setBackupConfig(frequency, maxKept)
      backupScheduler.schedule(frequency)
      _statusBanner.value =
        if (frequency == BackupFrequency.OFF) "Scheduled backups disabled."
        else "Scheduled ${frequency.displayName.lowercase()} backups configured (keep max $maxKept)."
    }

  fun importNoteFromFile(uri: Uri) = viewModelScope.launch {
    documentImporter.importFromUri(uri).onSuccess { data ->
      noteRepository.createNote(
        title = data.title,
        contentMarkdown = data.contentMarkdown,
        checklist = data.checklist,
        tagNames = data.tags,
      )
      widgetUpdater.refreshWidgets(context)
      _statusBanner.value = "Imported \"${data.title}\" into your notes."
    }.onFailure { err ->
      _statusBanner.value = "Import failed: ${err.localizedMessage}"
    }
  }
}
