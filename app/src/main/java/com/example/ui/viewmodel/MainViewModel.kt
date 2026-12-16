package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AttachmentType
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.UserPreferences
import com.example.data.repository.NoteRepository
import com.example.localization.AppLocaleManager
import com.example.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val preferencesRepository: PreferencesRepository,
  private val noteRepository: NoteRepository,
  private val widgetUpdater: WidgetUpdater,
) : ViewModel() {

  val preferences: StateFlow<UserPreferences> =
    preferencesRepository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = UserPreferences(),
    )

  private val _isAppUnlocked = MutableStateFlow(false)
  val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

  private var backgroundedTimestampMs: Long = 0L
  private var initialLockEvaluated = false

  init {
    viewModelScope.launch {
      val initialPrefs = preferencesRepository.preferencesFlow.first()
      if (!initialLockEvaluated) {
        initialLockEvaluated = true
        _isAppUnlocked.value = !initialPrefs.appLockEnabled
      }
      if (initialPrefs.languageTag.isNotBlank()) {
        AppLocaleManager.applyLanguage(initialPrefs.languageTag)
      }
    }
  }

  fun onAppBackgrounded() {
    backgroundedTimestampMs = System.currentTimeMillis()
  }

  fun onAppForegrounded() {
    val prefs = preferences.value
    if (!prefs.appLockEnabled) {
      _isAppUnlocked.value = true
      return
    }
    if (backgroundedTimestampMs > 0L) {
      val elapsedSec = (System.currentTimeMillis() - backgroundedTimestampMs) / 1000L
      if (elapsedSec >= prefs.autoLockSeconds) {
        _isAppUnlocked.value = false
      }
    }
  }

  fun lockAppNow() {
    if (preferences.value.appLockEnabled) {
      _isAppUnlocked.value = false
    }
  }

  fun unlockWithBiometric() {
    _isAppUnlocked.value = true
  }

  suspend fun verifyAndUnlockPin(pin: String): Boolean {
    val ok = preferencesRepository.verifyAppLockPin(pin)
    if (ok) {
      _isAppUnlocked.value = true
    }
    return ok
  }

  fun completeOnboarding() {
    viewModelScope.launch {
      preferencesRepository.setOnboardingCompleted(true)
    }
  }

  suspend fun createNoteFromSharedContent(
    sharedTitle: String?,
    sharedText: String?,
    sharedImages: List<Uri>,
  ): Long {
    val noteId =
      noteRepository.createNote(
        title = sharedTitle?.takeIf { it.isNotBlank() } ?: "Shared Note",
        contentMarkdown = sharedText.orEmpty(),
      )
    sharedImages.forEach { uri ->
      noteRepository.importAttachmentFromUri(noteId, uri, AttachmentType.IMAGE)
    }
    widgetUpdater.refreshWidgets(context)
    return noteId
  }
}
