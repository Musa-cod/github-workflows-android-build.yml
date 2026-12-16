package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.backup.BackupRecord
import com.example.data.preferences.AppColorTheme
import com.example.data.preferences.AppFontChoice
import com.example.data.preferences.BackupFrequency
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.WritingStyle
import com.example.localization.SupportedLanguages
import com.example.ui.viewmodel.SettingsViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel = hiltViewModel(),
) {
  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

  var showLanguageSheet by remember { mutableStateOf(false) }
  var showCustomColorDialog by remember { mutableStateOf(false) }
  var showSetPinDialog by remember { mutableStateOf(false) }
  var showBackupPasswordDialog by remember { mutableStateOf(false) }
  var showDriveBackupPasswordDialog by remember { mutableStateOf(false) }
  var showScheduleBackupDialog by remember { mutableStateOf(false) }
  var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
  var pendingRestoreRecord by remember { mutableStateOf<BackupRecord?>(null) }
  var pendingDriveBackupPassword by remember { mutableStateOf<String?>(null) }

  val driveBackupCreator =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      val pwd = pendingDriveBackupPassword
      if (uri != null && !pwd.isNullOrBlank()) {
        viewModel.exportBackupToCloudOrSafUri(pwd, uri)
      }
      pendingDriveBackupPassword = null
    }

  val restoreBackupPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      pendingRestoreUri = uri
    }

  val importNotePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let { viewModel.importNoteFromFile(it) }
    }

  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(stringResource(R.string.nav_settings)) })

    statusBanner?.let { msg ->
      ElevatedCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(12.dp),
        ) {
          Text(msg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          TextButton(onClick = viewModel::clearStatusBanner) {
            Text(stringResource(R.string.close))
          }
        }
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      // 1. Appearance & Typography
      item {
        SectionHeader(Icons.Filled.Palette, stringResource(R.string.settings_appearance))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
                ThemeMode.AMOLED to R.string.theme_amoled,
              ).forEach { (mode, labelRes) ->
                FilterChip(
                  selected = prefs.themeMode == mode,
                  onClick = { viewModel.setThemeMode(mode) },
                  label = { Text(stringResource(labelRes)) },
                )
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(stringResource(R.string.dynamic_color), modifier = Modifier.weight(1f))
              Switch(
                checked = prefs.useDynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
              )
            }

            Text(stringResource(R.string.color_theme_presets), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(AppColorTheme.entries.filter { it != AppColorTheme.CUSTOM }) { theme ->
                val selected = prefs.colorTheme == theme && !prefs.useDynamicColor
                Box(
                  modifier =
                    Modifier
                      .size(48.dp)
                      .clip(CircleShape)
                      .background(theme.primaryColor)
                      .border(
                        width = if (selected) 3.dp else 1.dp,
                        color =
                          if (selected) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        shape = CircleShape,
                      )
                      .clickable { viewModel.setColorTheme(theme) }
                )
              }
            }

            OutlinedButton(
              onClick = { showCustomColorDialog = true },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.ColorLens, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.custom_color_picker))
            }

            HorizontalDivider()
            Text(stringResource(R.string.font_family), style = MaterialTheme.typography.titleSmall)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AppFontChoice.entries.forEach { font ->
                FilterChip(
                  selected = prefs.fontChoice == font,
                  onClick = { viewModel.setFontChoice(font) },
                  label = { Text(font.displayName) },
                )
              }
            }

            Text("${stringResource(R.string.font_size)}: ${prefs.fontSizeSp.toInt()} sp")
            Slider(
              value = prefs.fontSizeSp,
              onValueChange = viewModel::setFontSize,
              valueRange = 12f..26f,
            )

            Text(
              "${stringResource(R.string.line_spacing)}: ${"%.1f".format(prefs.lineSpacingMultiplier)}x"
            )
            Slider(
              value = prefs.lineSpacingMultiplier,
              onValueChange = viewModel::setLineSpacing,
              valueRange = 1.0f..2.0f,
            )
          }
        }
      }

      // 2. Language & Region (95+ languages including Urdu & Roman Urdu)
      item {
        SectionHeader(Icons.Filled.Language, stringResource(R.string.settings_language))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
          val currentLang =
            SupportedLanguages.all.find { it.tag.equals(prefs.languageTag, ignoreCase = true) }
              ?: SupportedLanguages.all.first()
          ListItem(
            headlineContent = { Text(stringResource(R.string.select_language)) },
            supportingContent = { Text("${currentLang.nativeName} (${currentLang.englishName})") },
            trailingContent = {
              OutlinedButton(
                onClick = { showLanguageSheet = true },
                modifier = Modifier.testTag("open_language_picker"),
              ) {
                Text("Change")
              }
            },
          )
        }
      }

      // 3. Privacy & Security
      item {
        SectionHeader(Icons.Filled.Security, stringResource(R.string.settings_security))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.enable_app_lock), fontWeight = FontWeight.Medium)
                Text(
                  if (prefs.appLockEnabled) "Protected with PIN/Password" else "Disabled",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (prefs.appLockEnabled) {
                TextButton(onClick = viewModel::disableAppLock) { Text("Disable") }
              }
              Button(
                onClick = { showSetPinDialog = true },
                modifier = Modifier.testTag("set_app_lock_button"),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (prefs.appLockEnabled) "Change" else "Set PIN")
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Text(stringResource(R.string.enable_biometric), modifier = Modifier.weight(1f))
              Switch(
                checked = prefs.biometricEnabled,
                enabled = prefs.appLockEnabled,
                onCheckedChange = viewModel::setBiometricEnabled,
              )
            }

            Text("${stringResource(R.string.auto_lock_timeout)}: ${prefs.autoLockSeconds}s")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(0, 30, 60, 300).forEach { sec ->
                FilterChip(
                  selected = prefs.autoLockSeconds == sec,
                  onClick = { viewModel.setAutoLockSeconds(sec) },
                  label = { Text(if (sec == 0) "Immediate" else "${sec}s") },
                )
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Text(stringResource(R.string.screenshot_protection), modifier = Modifier.weight(1f))
              Switch(
                checked = prefs.screenshotProtectionEnabled,
                onCheckedChange = viewModel::setScreenshotProtection,
              )
            }
          }
        }
      }

      // 5. Backup, Restore & Import
      item {
        SectionHeader(Icons.Filled.Backup, stringResource(R.string.settings_backup))
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (prefs.lastBackupTimestamp > 0L) {
              val lastStr =
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                  .format(Date(prefs.lastBackupTimestamp))
              Text(
                text = "Last backup: $lastStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Button(
              onClick = { showBackupPasswordDialog = true },
              modifier = Modifier.fillMaxWidth().testTag("create_local_backup_button"),
            ) {
              Icon(Icons.Filled.Backup, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.create_local_backup))
            }
            OutlinedButton(
              onClick = { restoreBackupPicker.launch(arrayOf("application/zip", "*/*")) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.restore_backup))
            }
            OutlinedButton(
              onClick = { showDriveBackupPasswordDialog = true },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.CloudUpload, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.backup_to_drive_saf))
            }
            OutlinedButton(
              onClick = { showScheduleBackupDialog = true },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.Schedule, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("${stringResource(R.string.scheduled_backups)}: ${prefs.backupFrequency.displayName}")
            }
            OutlinedButton(
              onClick = { importNotePicker.launch(arrayOf("text/plain", "text/markdown", "*/*")) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.FileOpen, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.import_txt_md))
            }

            if (localBackups.isNotEmpty()) {
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              Text("Saved Local Backups (${localBackups.size})", style = MaterialTheme.typography.titleSmall)
              localBackups.forEach { rec ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(rec.fileName, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      "${rec.sizeBytes / 1024} KB",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  TextButton(onClick = { pendingRestoreRecord = rec }) {
                    Text(stringResource(R.string.restore))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Language Picker Sheet (95+ languages)
  if (showLanguageSheet) {
    var query by remember { mutableStateOf("") }
    val filtered =
      remember(query) {
        if (query.isBlank()) SupportedLanguages.all
        else {
          SupportedLanguages.all.filter {
            it.englishName.contains(query, ignoreCase = true) ||
              it.nativeName.contains(query, ignoreCase = true) ||
              it.tag.contains(query, ignoreCase = true)
          }
        }
      }
    ModalBottomSheet(onDismissRequest = { showLanguageSheet = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.search_languages)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
          items(filtered, key = { it.tag }) { lang ->
            ListItem(
              headlineContent = { Text(lang.nativeName, fontWeight = FontWeight.Medium) },
              supportingContent = { Text("${lang.englishName} (${lang.tag})${if (lang.isRtl) " • RTL" else ""}") },
              trailingContent = {
                if (prefs.languageTag.equals(lang.tag, ignoreCase = true)) {
                  Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
              },
              modifier =
                Modifier.fillMaxWidth().clickable {
                  viewModel.setLanguage(lang.tag)
                  showLanguageSheet = false
                },
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  // Custom Color Picker Dialog
  if (showCustomColorDialog) {
    val init = Color(prefs.customColorArgb)
    var red by remember { mutableFloatStateOf(init.red) }
    var green by remember { mutableFloatStateOf(init.green) }
    var blue by remember { mutableFloatStateOf(init.blue) }
    val previewColor = Color(red, green, blue, 1f)
    AlertDialog(
      onDismissRequest = { showCustomColorDialog = false },
      title = { Text(stringResource(R.string.custom_color_picker)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(previewColor)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), MaterialTheme.shapes.medium)
          )
          Text("R: ${(red * 255).toInt()}")
          Slider(value = red, onValueChange = { red = it })
          Text("G: ${(green * 255).toInt()}")
          Slider(value = green, onValueChange = { green = it })
          Text("B: ${(blue * 255).toInt()}")
          Slider(value = blue, onValueChange = { blue = it })
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.setCustomColor(previewColor.toArgb())
            showCustomColorDialog = false
          }
        ) { Text(stringResource(R.string.save)) }
      },
      dismissButton = {
        TextButton(onClick = { showCustomColorDialog = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }

  if (showSetPinDialog) {
    NotePasswordDialog(
      title = stringResource(R.string.enable_app_lock),
      onConfirm = { pin ->
        viewModel.setAppLockPin(pin)
        showSetPinDialog = false
      },
      onDismiss = { showSetPinDialog = false },
    )
  }

  if (showBackupPasswordDialog) {
    NotePasswordDialog(
      title = stringResource(R.string.create_local_backup),
      onConfirm = { pwd ->
        viewModel.createLocalEncryptedBackup(pwd)
        showBackupPasswordDialog = false
      },
      onDismiss = { showBackupPasswordDialog = false },
    )
  }

  if (showDriveBackupPasswordDialog) {
    NotePasswordDialog(
      title = stringResource(R.string.backup_to_drive_saf),
      onConfirm = { pwd ->
        pendingDriveBackupPassword = pwd
        showDriveBackupPasswordDialog = false
        driveBackupCreator.launch("InkVault_Cloud_Backup_${System.currentTimeMillis()}.zip")
      },
      onDismiss = { showDriveBackupPasswordDialog = false },
    )
  }

  pendingRestoreUri?.let { uri ->
    NotePasswordDialog(
      title = stringResource(R.string.restore_backup),
      onConfirm = { pwd ->
        viewModel.restoreBackupFromUri(uri, pwd)
        pendingRestoreUri = null
      },
      onDismiss = { pendingRestoreUri = null },
    )
  }

  pendingRestoreRecord?.let { rec ->
    NotePasswordDialog(
      title = "${stringResource(R.string.restore)}: ${rec.fileName}",
      onConfirm = { pwd ->
        viewModel.restoreBackupFromLocalFile(rec, pwd)
        pendingRestoreRecord = null
      },
      onDismiss = { pendingRestoreRecord = null },
    )
  }

  if (showScheduleBackupDialog) {
    var freq by remember { mutableStateOf(prefs.backupFrequency) }
    var maxKept by remember { mutableIntStateOf(prefs.maxKeptBackups) }
    var autoPwd by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showScheduleBackupDialog = false },
      title = { Text(stringResource(R.string.scheduled_backups)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BackupFrequency.entries.forEach { option ->
              FilterChip(
                selected = freq == option,
                onClick = { freq = option },
                label = { Text(option.displayName) },
              )
            }
          }
          Text("${stringResource(R.string.max_kept_backups)}: $maxKept")
          Slider(
            value = maxKept.toFloat(),
            onValueChange = { maxKept = it.toInt() },
            valueRange = 1f..20f,
          )
          if (freq != BackupFrequency.OFF) {
            OutlinedTextField(
              value = autoPwd,
              onValueChange = { autoPwd = it },
              label = { Text("Backup encryption password") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
            )
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.configureScheduledBackup(freq, maxKept, autoPwd)
            showScheduleBackupDialog = false
          }
        ) { Text(stringResource(R.string.save)) }
      },
      dismissButton = {
        TextButton(onClick = { showScheduleBackupDialog = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }
}

@Composable
private fun SectionHeader(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(bottom = 8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}
