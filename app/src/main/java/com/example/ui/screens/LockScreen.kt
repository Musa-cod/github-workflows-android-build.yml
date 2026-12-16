package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.security.BiometricHelper
import kotlinx.coroutines.launch

@Composable
fun LockScreen(
  biometricEnabled: Boolean,
  onVerifyPin: suspend (String) -> Boolean,
  onBiometricUnlocked: () -> Unit,
) {
  val context = LocalContext.current
  val biometricHelper = remember(context) { BiometricHelper(context.applicationContext) }
  val scope = rememberCoroutineScope()

  var pinInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  val invalidMsg = stringResource(R.string.lock_invalid_pin)
  val bioTitle = stringResource(R.string.lock_title)
  val bioSubtitle = stringResource(R.string.lock_biometric_subtitle)
  val cancelText = stringResource(R.string.cancel)

  val launchBiometric = {
    val activity = context as? FragmentActivity
    if (activity != null && biometricHelper.isBiometricAvailable()) {
      biometricHelper.authenticate(
        activity = activity,
        title = bioTitle,
        subtitle = bioSubtitle,
        negativeButtonText = cancelText,
        onSuccess = onBiometricUnlocked,
        onError = { msg -> errorText = msg },
      )
    }
  }

  LaunchedEffect(biometricEnabled) {
    if (biometricEnabled) {
      launchBiometric()
    }
  }

  Scaffold { innerPadding ->
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(76.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = stringResource(R.string.lock_title),
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(20.dp),
        )
      }

      Spacer(modifier = Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.lock_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.lock_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(24.dp))
      OutlinedTextField(
        value = pinInput,
        onValueChange = {
          pinInput = it
          errorText = null
        },
        label = { Text(stringResource(R.string.lock_pin_label)) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { msg -> { Text(msg) } },
        modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp).testTag("lock_pin_input"),
      )

      Spacer(modifier = Modifier.height(16.dp))
      Button(
        onClick = {
          scope.launch {
            val ok = onVerifyPin(pinInput)
            if (!ok) errorText = invalidMsg
          }
        },
        modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp).height(50.dp).testTag("lock_unlock_button"),
      ) {
        Text(stringResource(R.string.lock_unlock_button))
      }

      if (biometricEnabled && biometricHelper.isBiometricAvailable()) {
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
          onClick = launchBiometric,
          modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp).height(50.dp).testTag("lock_biometric_button"),
        ) {
          Icon(Icons.Filled.Fingerprint, contentDescription = null)
          Spacer(modifier = Modifier.size(8.dp))
          Text(stringResource(R.string.lock_biometric_button))
        }
      }
    }
  }
}
