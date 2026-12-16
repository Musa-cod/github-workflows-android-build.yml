package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.ui.navigation.InkVaultShell
import com.example.ui.screens.LockScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.InkVaultTheme
import com.example.ui.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

  private val mainViewModel: MainViewModel by viewModels()

  private var pendingOpenNoteId by mutableStateOf<Long?>(null)
  private var pendingCreateNote by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingIntent(intent)

    setContent {
      val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
      val isUnlocked by mainViewModel.isAppUnlocked.collectAsStateWithLifecycle()

      LaunchedEffect(prefs.screenshotProtectionEnabled) {
        if (prefs.screenshotProtectionEnabled) {
          window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }

      InkVaultTheme(preferences = prefs) {
        when {
          !prefs.onboardingCompleted -> {
            OnboardingScreen(onFinish = mainViewModel::completeOnboarding)
          }
          prefs.appLockEnabled && !isUnlocked -> {
            LockScreen(
              biometricEnabled = prefs.biometricEnabled,
              onVerifyPin = mainViewModel::verifyAndUnlockPin,
              onBiometricUnlocked = mainViewModel::unlockWithBiometric,
            )
          }
          else -> {
            InkVaultShell(
              preferences = prefs,
              pendingOpenNoteId = pendingOpenNoteId,
              pendingCreateNote = pendingCreateNote,
              onConsumeDeepLink = {
                pendingOpenNoteId = null
                pendingCreateNote = false
              },
              onLockVaultNow =
                if (prefs.appLockEnabled) mainViewModel::lockAppNow else null,
            )
          }
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    mainViewModel.onAppForegrounded()
  }

  override fun onStop() {
    super.onStop()
    mainViewModel.onAppBackgrounded()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent == null) return
    val openNoteId = intent.getLongExtra(EXTRA_OPEN_NOTE_ID, -1L)
    if (openNoteId > 0L) {
      pendingOpenNoteId = openNoteId
      return
    }
    if (intent.getBooleanExtra(EXTRA_CREATE_NOTE, false)) {
      pendingCreateNote = true
      return
    }

    when (intent.action) {
      Intent.ACTION_SEND -> {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val imageUri = getParcelableUri(intent, Intent.EXTRA_STREAM)
        if (!sharedText.isNullOrBlank() || imageUri != null) {
          lifecycleScope.launch {
            val newId =
              mainViewModel.createNoteFromSharedContent(
                sharedTitle = sharedSubject,
                sharedText = sharedText,
                sharedImages = listOfNotNull(imageUri),
              )
            pendingOpenNoteId = newId
          }
        }
      }
      Intent.ACTION_SEND_MULTIPLE -> {
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val images = getParcelableUriList(intent, Intent.EXTRA_STREAM)
        if (!sharedText.isNullOrBlank() || images.isNotEmpty()) {
          lifecycleScope.launch {
            val newId =
              mainViewModel.createNoteFromSharedContent(
                sharedTitle = sharedSubject,
                sharedText = sharedText,
                sharedImages = images,
              )
            pendingOpenNoteId = newId
          }
        }
      }
    }
  }

  @Suppress("DEPRECATION")
  private fun getParcelableUri(intent: Intent, key: String): Uri? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableExtra(key, Uri::class.java)
    } else {
      intent.getParcelableExtra(key)
    }
  }

  @Suppress("DEPRECATION")
  private fun getParcelableUriList(intent: Intent, key: String): List<Uri> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableArrayListExtra(key, Uri::class.java) ?: emptyList()
    } else {
      intent.getParcelableArrayListExtra<Uri>(key) ?: emptyList()
    }
  }

  companion object {
    const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
    const val EXTRA_CREATE_NOTE = "extra_create_note"
  }
}
