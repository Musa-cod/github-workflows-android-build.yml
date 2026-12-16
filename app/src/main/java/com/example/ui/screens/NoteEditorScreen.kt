package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AttachmentType
import com.example.data.preferences.UserPreferences
import com.example.editor.RichFormatAction
import com.example.editor.RichTextFormatter
import com.example.export.ExportFormat
import com.example.ui.viewmodel.NoteEditorViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
  noteId: Long,
  startWithVoiceDictation: Boolean = false,
  preferences: UserPreferences,
  onNavigateBack: () -> Unit,
  viewModel: NoteEditorViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(noteId) {
    viewModel.loadNote(noteId)
  }

  DisposableEffect(Unit) {
    onDispose {
      viewModel.saveNow(recordVersion = true, summary = "Closed editor")
    }
  }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
  val versions by viewModel.versions.collectAsStateWithLifecycle()

  var overflowExpanded by remember { mutableStateOf(false) }
  var showVersionSheet by remember { mutableStateOf(false) }
  var showExportSheet by remember { mutableStateOf(false) }
  var showNotebookDialog by remember { mutableStateOf(false) }
  var showAddTagDialog by remember { mutableStateOf(false) }
  var showLockDialog by remember { mutableStateOf(false) }
  var showRemoveLockDialog by remember { mutableStateOf(false) }
  var showReminderDialog by remember { mutableStateOf(false) }
  var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }

  var contentFieldValue by remember(uiState.noteId, uiState.isUnlockedForSession) {
    mutableStateOf(TextFieldValue(uiState.contentMarkdown))
  }
  LaunchedEffect(uiState.contentMarkdown) {
    if (contentFieldValue.text != uiState.contentMarkdown) {
      val clampedPos = contentFieldValue.selection.start.coerceIn(0, uiState.contentMarkdown.length)
      contentFieldValue = TextFieldValue(uiState.contentMarkdown, TextRange(clampedPos))
    }
  }

  // Zero-permission Photo Picker
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let { viewModel.attachFromUri(it, AttachmentType.IMAGE) }
    }

  // File picker via SAF
  val filePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let { viewModel.attachFromUri(it, AttachmentType.FILE) }
    }

  // SAF Export document creator
  val exportCreatorLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
      val fmt = pendingExportFormat
      if (uri != null && fmt != null) {
        scope.launch {
          viewModel.exportToUri(fmt, uri).onSuccess {
            snackbarHostState.showSnackbar("Exported ${fmt.extension.uppercase()} successfully")
          }.onFailure {
            snackbarHostState.showSnackbar("Export failed: ${it.localizedMessage}")
          }
        }
      }
      pendingExportFormat = null
    }

  // Audio permission launcher for voice memo
  val audioPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        viewModel.toggleAudioRecording()
      } else {
        scope.launch { snackbarHostState.showSnackbar("Microphone permission is needed to record audio.") }
      }
    }

  // Notification permission launcher for reminders on API 33+
  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        showReminderDialog = true
      } else {
        scope.launch { snackbarHostState.showSnackbar("Notification permission denied; reminder may not alert.") }
      }
    }

  // SpeechRecognizer Voice-to-Text launcher
  val speechLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
          viewModel.appendVoiceText(spoken)
        }
      }
    }

  val launchSpeechDictation: () -> Unit = {
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferences.languageTag)
        putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.voice_note_dictate))
      }
    runCatching { speechLauncher.launch(intent) }.onFailure {
      scope.launch { snackbarHostState.showSnackbar("Speech recognition unavailable on this device.") }
    }
  }

  LaunchedEffect(startWithVoiceDictation, uiState.isLoading) {
    if (startWithVoiceDictation && !uiState.isLoading && uiState.isUnlockedForSession) {
      launchSpeechDictation()
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(
            onClick = {
              viewModel.saveNow(recordVersion = true, summary = "Closed editor")
              onNavigateBack()
            },
            modifier = Modifier.testTag("editor_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        title = {
          Text(
            text =
              if (uiState.isSaving) stringResource(R.string.saving)
              else stringResource(R.string.saved),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        actions = {
          if (uiState.isUnlockedForSession) {
            IconButton(
              onClick = viewModel::undo,
              enabled = uiState.canUndo,
              modifier = Modifier.testTag("editor_undo_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.undo))
            }
            IconButton(
              onClick = viewModel::redo,
              enabled = uiState.canRedo,
              modifier = Modifier.testTag("editor_redo_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.redo))
            }
            IconButton(
              onClick = viewModel::togglePreviewMode,
              modifier = Modifier.testTag("editor_preview_toggle"),
            ) {
              Icon(
                imageVector = if (uiState.isPreviewMode) Icons.Filled.Edit else Icons.Filled.Visibility,
                contentDescription =
                  if (uiState.isPreviewMode) stringResource(R.string.edit_mode)
                  else stringResource(R.string.preview_mode),
              )
            }
            Box {
              IconButton(
                onClick = { overflowExpanded = true },
                modifier = Modifier.testTag("editor_more_button"),
              ) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
              }
              DropdownMenu(expanded = overflowExpanded, onDismissRequest = { overflowExpanded = false }) {
                DropdownMenuItem(
                  text = { Text(if (uiState.isPinned) stringResource(R.string.unpin) else stringResource(R.string.pin)) },
                  leadingIcon = {
                    Icon(
                      if (uiState.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                      contentDescription = null,
                    )
                  },
                  onClick = { overflowExpanded = false; viewModel.togglePin() },
                )
                DropdownMenuItem(
                  text = {
                    Text(if (uiState.isFavorite) stringResource(R.string.unfavorite) else stringResource(R.string.favorite))
                  },
                  leadingIcon = {
                    Icon(
                      if (uiState.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                      contentDescription = null,
                    )
                  },
                  onClick = { overflowExpanded = false; viewModel.toggleFavorite() },
                )
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.nav_notebooks)) },
                  onClick = { overflowExpanded = false; showNotebookDialog = true },
                )
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.reminder)) },
                  leadingIcon = { Icon(Icons.Filled.Alarm, contentDescription = null) },
                  onClick = {
                    overflowExpanded = false
                    if (
                      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                          PackageManager.PERMISSION_GRANTED
                    ) {
                      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                      showReminderDialog = true
                    }
                  },
                )
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.version_history)) },
                  leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                  onClick = { overflowExpanded = false; showVersionSheet = true },
                )
                DropdownMenuItem(
                  text = { Text("${stringResource(R.string.export_note)} / ${stringResource(R.string.share_note)}") },
                  leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                  onClick = { overflowExpanded = false; showExportSheet = true },
                )
                DropdownMenuItem(
                  text = {
                    Text(
                      if (uiState.isLocked) stringResource(R.string.remove_note_lock)
                      else stringResource(R.string.lock_note)
                    )
                  },
                  leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                  onClick = {
                    overflowExpanded = false
                    if (uiState.isLocked) showRemoveLockDialog = true else showLockDialog = true
                  },
                )
              }
            }
          }
        },
      )
    },
    bottomBar = {
      if (uiState.isUnlockedForSession && !uiState.isLoading) {
        Surface(
          tonalElevation = 3.dp,
          modifier = Modifier.fillMaxWidth().imePadding(),
        ) {
          Column {
            if (!uiState.isPreviewMode) {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                item {
                  FormatIconButton(Icons.Filled.FormatBold, "Bold") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.BOLD, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.FormatItalic, "Italic") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.ITALIC, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.FormatUnderlined, "Underline") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.UNDERLINE, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.FormatStrikethrough, "Strikethrough") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.STRIKETHROUGH, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  TextButton(
                    onClick = {
                      applyFormatAndUpdate(contentFieldValue, RichFormatAction.H1, viewModel) {
                        contentFieldValue = it
                      }
                    }
                  ) { Text("H1", fontWeight = FontWeight.Bold) }
                }
                item {
                  TextButton(
                    onClick = {
                      applyFormatAndUpdate(contentFieldValue, RichFormatAction.H2, viewModel) {
                        contentFieldValue = it
                      }
                    }
                  ) { Text("H2", fontWeight = FontWeight.Bold) }
                }
                item {
                  TextButton(
                    onClick = {
                      applyFormatAndUpdate(contentFieldValue, RichFormatAction.H3, viewModel) {
                        contentFieldValue = it
                      }
                    }
                  ) { Text("H3", fontWeight = FontWeight.Bold) }
                }
                item {
                  FormatIconButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bullet list") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.BULLET_LIST, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.FormatListNumbered, "Numbered list") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.NUMBERED_LIST, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.FormatQuote, "Quote") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.QUOTE, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
                item {
                  FormatIconButton(Icons.Filled.Code, "Code block") {
                    applyFormatAndUpdate(contentFieldValue, RichFormatAction.CODE_BLOCK, viewModel) {
                      contentFieldValue = it
                    }
                  }
                }
              }
              HorizontalDivider()
            }
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                }
              ) {
                Icon(Icons.Filled.Image, contentDescription = stringResource(R.string.attach_image))
              }
              IconButton(
                onClick = {
                  val granted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                      PackageManager.PERMISSION_GRANTED
                  if (granted) viewModel.toggleAudioRecording()
                  else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              ) {
                Icon(
                  imageVector = if (uiState.isRecordingAudio) Icons.Filled.Stop else Icons.Filled.Mic,
                  contentDescription =
                    if (uiState.isRecordingAudio) stringResource(R.string.stop_recording)
                    else stringResource(R.string.attach_audio),
                  tint =
                    if (uiState.isRecordingAudio) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
              IconButton(onClick = { filePickerLauncher.launch(arrayOf("*/*")) }) {
                Icon(Icons.Filled.AttachFile, contentDescription = stringResource(R.string.attach_file))
              }
              IconButton(onClick = launchSpeechDictation) {
                Icon(Icons.Filled.RecordVoiceOver, contentDescription = stringResource(R.string.dictate))
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    if (uiState.isLoading) {
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    } else if (uiState.isLocked && !uiState.isUnlockedForSession) {
      LockedNoteGate(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        onUnlock = { pwd ->
          scope.launch {
            val ok = viewModel.unlockNoteWithPassword(pwd)
            if (!ok) snackbarHostState.showSnackbar(context.getString(R.string.lock_invalid_pin))
          }
        },
      )
    } else {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
      ) {
        // Metadata chips: Notebook + Reminder + Tags
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val notebookName = notebooks.find { it.id == uiState.notebookId }?.name
          AssistChip(
            onClick = { showNotebookDialog = true },
            label = { Text(notebookName ?: stringResource(R.string.no_parent_root)) },
          )
          uiState.reminderAt?.let { remTime ->
            if (remTime > System.currentTimeMillis()) {
              AssistChip(
                onClick = { showReminderDialog = true },
                leadingIcon = { Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                  Text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(remTime)))
                },
              )
            }
          }
          uiState.tags.forEach { tag ->
            InputChip(
              selected = false,
              onClick = { viewModel.removeTag(tag.id) },
              label = { Text("#${tag.name} ×") },
            )
          }
          AssistChip(
            onClick = { showAddTagDialog = true },
            label = { Text("+ ${stringResource(R.string.add_tag)}") },
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
          value = uiState.title,
          onValueChange = viewModel::onTitleChanged,
          placeholder = { Text(stringResource(R.string.note_title_hint), style = MaterialTheme.typography.headlineSmall) },
          textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = Color.Transparent,
              unfocusedBorderColor = Color.Transparent,
            ),
          modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
        )

        if (uiState.isPreviewMode) {
          val rendered =
            RichTextFormatter.renderRichPreview(
              markdown = uiState.contentMarkdown,
              accentColor = MaterialTheme.colorScheme.primary,
              codeBgColor = MaterialTheme.colorScheme.surfaceVariant,
              baseFontSizeSp = preferences.fontSizeSp,
            )
          Text(
            text = rendered,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          )
        } else {
          OutlinedTextField(
            value = contentFieldValue,
            onValueChange = { next ->
              contentFieldValue = next
              viewModel.onContentChanged(next.text)
            },
            placeholder = { Text(stringResource(R.string.note_content_hint)) },
            textStyle = MaterialTheme.typography.bodyLarge,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
              ),
            modifier = Modifier.fillMaxWidth().testTag("editor_content_input"),
          )
        }

        // Interactive Checklist with Drag-and-Drop Reorder
        Spacer(modifier = Modifier.height(16.dp))
        ChecklistSection(
          checklist = uiState.checklist,
          onAdd = viewModel::addChecklistItem,
          onToggle = viewModel::toggleChecklistItem,
          onDelete = viewModel::deleteChecklistItem,
          onReorder = viewModel::reorderChecklist,
        )

        // Attachments Section
        if (uiState.attachments.isNotEmpty()) {
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = stringResource(R.string.attachments),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(modifier = Modifier.height(8.dp))
          uiState.attachments.forEach { att ->
            ElevatedCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(10.dp),
              ) {
                when (att.type) {
                  AttachmentType.IMAGE -> {
                    AsyncImage(
                      model = File(att.filePath),
                      contentDescription = att.displayName,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                  }
                  AttachmentType.AUDIO -> {
                    IconButton(onClick = { viewModel.togglePlayAudio(att) }) {
                      Icon(
                        imageVector =
                          if (uiState.playingAttachmentId == att.id) Icons.Filled.Stop
                          else Icons.Filled.PlayArrow,
                        contentDescription = "Play voice memo",
                      )
                    }
                  }
                  AttachmentType.FILE -> {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.padding(8.dp))
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(att.displayName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                  Text(
                    "${att.sizeBytes / 1024} KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(onClick = { viewModel.deleteAttachment(att.id) }) {
                  Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(80.dp))
      }
    }
  }

  // Sheets & Dialogs

  if (showVersionSheet) {
    VersionHistoryBottomSheet(
      versions = versions,
      onRestoreVersion = viewModel::restoreVersion,
      onDismiss = { showVersionSheet = false },
    )
  }

  if (showExportSheet) {
    ExportAndShareSheet(
      onExportFormat = { fmt ->
        pendingExportFormat = fmt
        val safeBase = uiState.title.ifBlank { "note" }.replace(Regex("[^A-Za-z0-9_-]"), "_")
        exportCreatorLauncher.launch("$safeBase.${fmt.extension}")
      },
      onShareText = {
        val shareIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, uiState.title)
            putExtra(Intent.EXTRA_TEXT, viewModel.buildPlainTextForShare())
          }
        context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_note)))
      },
      onSharePdf = {
        scope.launch {
          viewModel.prepareShareUri(ExportFormat.PDF).onSuccess { uri ->
            shareUriWithChooser(context, uri, ExportFormat.PDF.mimeType)
          }
        }
      },
      onShareImage = {
        scope.launch {
          viewModel.prepareShareUri(ExportFormat.PNG).onSuccess { uri ->
            shareUriWithChooser(context, uri, ExportFormat.PNG.mimeType)
          }
        }
      },
      onDismiss = { showExportSheet = false },
    )
  }

  if (showNotebookDialog) {
    NotebookSelectorDialog(
      notebooks = notebooks,
      selectedNotebookId = uiState.notebookId,
      onSelect = viewModel::setNotebook,
      onDismiss = { showNotebookDialog = false },
    )
  }

  if (showAddTagDialog) {
    var tagInput by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddTagDialog = false },
      title = { Text(stringResource(R.string.add_tag)) },
      text = {
        OutlinedTextField(
          value = tagInput,
          onValueChange = { tagInput = it },
          singleLine = true,
          label = { Text(stringResource(R.string.tags)) },
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.addTag(tagInput)
            showAddTagDialog = false
          }
        ) { Text(stringResource(R.string.save)) }
      },
      dismissButton = {
        TextButton(onClick = { showAddTagDialog = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }

  if (showLockDialog) {
    NotePasswordDialog(
      title = stringResource(R.string.lock_note),
      onConfirm = { pwd ->
        scope.launch {
          viewModel.lockCurrentNote(pwd)
          showLockDialog = false
        }
      },
      onDismiss = { showLockDialog = false },
    )
  }

  if (showRemoveLockDialog) {
    NotePasswordDialog(
      title = stringResource(R.string.remove_note_lock),
      onConfirm = { pwd ->
        scope.launch {
          val ok = viewModel.removeNoteLock(pwd)
          showRemoveLockDialog = false
          if (!ok) snackbarHostState.showSnackbar(context.getString(R.string.lock_invalid_pin))
        }
      },
      onDismiss = { showRemoveLockDialog = false },
    )
  }

  if (showReminderDialog) {
    AlertDialog(
      onDismissRequest = { showReminderDialog = false },
      title = { Text(stringResource(R.string.reminder)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val now = System.currentTimeMillis()
          listOf(
            "In 15 minutes" to (now + 15 * 60_000L),
            "In 1 hour" to (now + 60 * 60_000L),
            "Tomorrow (+24h)" to (now + 24 * 60 * 60_000L),
          ).forEach { (label, triggerAt) ->
            OutlinedButton(
              onClick = {
                viewModel.setReminder(triggerAt)
                showReminderDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(label)
            }
          }
          if (uiState.reminderAt != null) {
            TextButton(
              onClick = {
                viewModel.setReminder(null)
                showReminderDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(stringResource(R.string.clear_reminder))
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showReminderDialog = false }) { Text(stringResource(R.string.close)) }
      },
    )
  }
}

@Composable
private fun FormatIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  onClick: () -> Unit,
) {
  IconButton(onClick = onClick) {
    Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
  }
}

private fun applyFormatAndUpdate(
  current: TextFieldValue,
  action: RichFormatAction,
  viewModel: NoteEditorViewModel,
  onFieldUpdate: (TextFieldValue) -> Unit,
) {
  val (updated, range) =
    RichTextFormatter.applyFormat(
      text = current.text,
      selectionStart = current.selection.min,
      selectionEnd = current.selection.max,
      action = action,
    )
  onFieldUpdate(TextFieldValue(updated, TextRange(range.first, range.last)))
  viewModel.onContentChanged(updated)
}

@Composable
private fun ChecklistSection(
  checklist: List<com.example.data.local.ChecklistItem>,
  onAdd: (String) -> Unit,
  onToggle: (String) -> Unit,
  onDelete: (String) -> Unit,
  onReorder: (Int, Int) -> Unit,
) {
  var newItemText by remember { mutableStateOf("") }
  var draggingIdx by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = stringResource(R.string.checklist),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
    )
    checklist.forEachIndexed { index, item ->
      val isDragging = index == draggingIdx
      Surface(
        tonalElevation = if (isDragging) 4.dp else 1.dp,
        shape = MaterialTheme.shapes.small,
        modifier =
          Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.DragHandle,
            contentDescription = stringResource(R.string.drag_reorder_hint),
            modifier =
              Modifier
                .padding(8.dp)
                .size(20.dp)
                .pointerInput(checklist.size) {
                  detectDragGesturesAfterLongPress(
                    onDragStart = {
                      draggingIdx = index
                      dragOffsetY = 0f
                    },
                    onDragEnd = {
                      draggingIdx = -1
                      dragOffsetY = 0f
                    },
                    onDrag = { change, amount ->
                      change.consume()
                      dragOffsetY += amount.y
                      if (dragOffsetY > 64f && draggingIdx < checklist.lastIndex) {
                        onReorder(draggingIdx, draggingIdx + 1)
                        draggingIdx++
                        dragOffsetY = 0f
                      } else if (dragOffsetY < -64f && draggingIdx > 0) {
                        onReorder(draggingIdx, draggingIdx - 1)
                        draggingIdx--
                        dragOffsetY = 0f
                      }
                    },
                  )
                },
          )
          Checkbox(checked = item.isChecked, onCheckedChange = { onToggle(item.id) })
          Text(
            text = item.text,
            textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
            color =
              if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { onDelete(item.id) }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      OutlinedTextField(
        value = newItemText,
        onValueChange = { newItemText = it },
        placeholder = { Text(stringResource(R.string.add_checklist_item)) },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = {
          onAdd(newItemText)
          newItemText = ""
        }
      ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_checklist_item))
      }
    }
  }
}

@Composable
private fun LockedNoteGate(
  modifier: Modifier = Modifier,
  onUnlock: (String) -> Unit,
) {
  var pwd by remember { mutableStateOf("") }
  Column(
    modifier = modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      Icons.Filled.Lock,
      contentDescription = stringResource(R.string.locked_note_preview),
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(48.dp),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(stringResource(R.string.locked_note_preview), style = MaterialTheme.typography.titleLarge)
    Spacer(modifier = Modifier.height(16.dp))
    OutlinedTextField(
      value = pwd,
      onValueChange = { pwd = it },
      label = { Text(stringResource(R.string.note_password_prompt)) },
      visualTransformation = PasswordVisualTransformation(),
      singleLine = true,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(onClick = { onUnlock(pwd) }) {
      Text(stringResource(R.string.unlock_note))
    }
  }
}

private fun shareUriWithChooser(context: android.content.Context, uri: Uri, mimeType: String) {
  val intent =
    Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_note)))
}
