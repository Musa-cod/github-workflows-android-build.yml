package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAction
import com.example.ai.AiResult
import com.example.ai.GeminiAiClient
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.data.local.ChecklistItem
import com.example.data.local.NoteVersionEntity
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookEntity
import com.example.data.local.TagEntity
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.WritingStyle
import com.example.data.repository.NoteRepository
import com.example.editor.EditorSnapshot
import com.example.editor.RichFormatAction
import com.example.editor.RichTextFormatter
import com.example.editor.UndoRedoManager
import com.example.export.DocumentExporter
import com.example.export.ExportFormat
import com.example.media.AudioRecorderPlayer
import com.example.reminders.ReminderScheduler
import com.example.ui.theme.toFontResId
import com.example.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class NoteEditorUiState(
  val noteId: Long = -1L,
  val isLoading: Boolean = true,
  val title: String = "",
  val contentMarkdown: String = "",
  val checklist: List<ChecklistItem> = emptyList(),
  val notebookId: Long? = null,
  val tags: List<TagEntity> = emptyList(),
  val attachments: List<AttachmentEntity> = emptyList(),
  val isPinned: Boolean = false,
  val isFavorite: Boolean = false,
  val isArchived: Boolean = false,
  val isLocked: Boolean = false,
  val isUnlockedForSession: Boolean = true,
  val reminderAt: Long? = null,
  val colorAccent: String? = null,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val isPreviewMode: Boolean = false,
  val isSaving: Boolean = false,
  val lastSavedAt: Long = 0L,
  val isRecordingAudio: Boolean = false,
  val playingAttachmentId: Long? = null,
  val aiLoading: Boolean = false,
  val aiResponse: String? = null,
  val aiError: String? = null,
  val statusMessage: String? = null,
)

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val noteRepository: NoteRepository,
  private val preferencesRepository: PreferencesRepository,
  private val geminiAiClient: GeminiAiClient,
  private val documentExporter: DocumentExporter,
  private val reminderScheduler: ReminderScheduler,
  private val audioRecorderPlayer: AudioRecorderPlayer,
  private val widgetUpdater: WidgetUpdater,
) : ViewModel() {

  private val _uiState = MutableStateFlow(NoteEditorUiState())
  val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

  val notebooks: StateFlow<List<NotebookEntity>> =
    noteRepository.observeAllNotebooks().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  private val _versions = MutableStateFlow<List<NoteVersionEntity>>(emptyList())
  val versions: StateFlow<List<NoteVersionEntity>> = _versions.asStateFlow()

  private val undoRedoManager = UndoRedoManager()
  private var autoSaveJob: Job? = null
  private var observeJob: Job? = null
  private var versionsJob: Job? = null
  private var sessionPassword: String? = null

  fun loadNote(noteId: Long) {
    if (_uiState.value.noteId == noteId && !_uiState.value.isLoading) return
    sessionPassword = null
    observeJob?.cancel()
    versionsJob?.cancel()

    viewModelScope.launch {
      val resolvedId = if (noteId <= 0L) noteRepository.createNote() else noteId
      val initial = noteRepository.getNoteById(resolvedId)
      if (initial != null) {
        val note = initial.note
        val checklist = noteRepository.parseChecklist(note.checklistJson)
        undoRedoManager.reset(EditorSnapshot(note.title, note.contentMarkdown))
        _uiState.value =
          NoteEditorUiState(
            noteId = note.id,
            isLoading = false,
            title = note.title,
            contentMarkdown = note.contentMarkdown,
            checklist = checklist,
            notebookId = note.notebookId,
            tags = initial.tags,
            attachments = initial.attachments,
            isPinned = note.isPinned,
            isFavorite = note.isFavorite,
            isArchived = note.isArchived,
            isLocked = note.isLocked,
            isUnlockedForSession = !note.isLocked,
            reminderAt = note.reminderAt,
            colorAccent = note.colorAccent,
            canUndo = false,
            canRedo = false,
            lastSavedAt = note.updatedAt,
          )
      } else {
        _uiState.update { it.copy(isLoading = false) }
      }

      observeJob =
        launch {
          noteRepository.observeNoteById(resolvedId).collect { details ->
            if (details != null) {
              _uiState.update { state ->
                state.copy(
                  tags = details.tags,
                  attachments = details.attachments,
                  isPinned = details.note.isPinned,
                  isFavorite = details.note.isFavorite,
                  isArchived = details.note.isArchived,
                  isLocked = details.note.isLocked,
                  notebookId = details.note.notebookId,
                  reminderAt = details.note.reminderAt,
                  colorAccent = details.note.colorAccent,
                )
              }
            }
          }
        }

      versionsJob =
        launch {
          noteRepository.observeVersions(resolvedId).collect { list ->
            _versions.value = list
          }
        }
    }
  }

  fun onTitleChanged(newTitle: String) {
    _uiState.update {
      it.copy(title = newTitle)
    }
    undoRedoManager.record(EditorSnapshot(newTitle, _uiState.value.contentMarkdown))
    updateUndoRedoFlags()
    scheduleAutoSave()
  }

  fun onContentChanged(newContent: String) {
    _uiState.update {
      it.copy(contentMarkdown = newContent)
    }
    undoRedoManager.record(EditorSnapshot(_uiState.value.title, newContent))
    updateUndoRedoFlags()
    scheduleAutoSave()
  }

  fun applyFormatting(selectionStart: Int, selectionEnd: Int, action: RichFormatAction): IntRange {
    val (updated, newSelection) =
      RichTextFormatter.applyFormat(
        text = _uiState.value.contentMarkdown,
        selectionStart = selectionStart,
        selectionEnd = selectionEnd,
        action = action,
      )
    onContentChanged(updated)
    return newSelection
  }

  fun undo() {
    val snap = undoRedoManager.undo() ?: return
    _uiState.update { it.copy(title = snap.title, contentMarkdown = snap.content) }
    updateUndoRedoFlags()
    scheduleAutoSave()
  }

  fun redo() {
    val snap = undoRedoManager.redo() ?: return
    _uiState.update { it.copy(title = snap.title, contentMarkdown = snap.content) }
    updateUndoRedoFlags()
    scheduleAutoSave()
  }

  private fun updateUndoRedoFlags() {
    _uiState.update {
      it.copy(canUndo = undoRedoManager.canUndo, canRedo = undoRedoManager.canRedo)
    }
  }

  fun togglePreviewMode() {
    _uiState.update { it.copy(isPreviewMode = !it.isPreviewMode) }
  }

  fun addChecklistItem(text: String) {
    if (text.isBlank()) return
    val newItem = ChecklistItem(UUID.randomUUID().toString(), text.trim(), false)
    _uiState.update { it.copy(checklist = it.checklist + newItem) }
    saveNow(recordVersion = true, summary = "Checklist updated")
  }

  fun toggleChecklistItem(itemId: String) {
    _uiState.update { state ->
      state.copy(
        checklist =
          state.checklist.map {
            if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
          }
      )
    }
    saveNow(recordVersion = false)
  }

  fun deleteChecklistItem(itemId: String) {
    _uiState.update { state ->
      state.copy(checklist = state.checklist.filterNot { it.id == itemId })
    }
    saveNow(recordVersion = false)
  }

  fun reorderChecklist(fromIndex: Int, toIndex: Int) {
    val current = _uiState.value.checklist.toMutableList()
    if (fromIndex !in current.indices || toIndex !in current.indices) return
    val moved = current.removeAt(fromIndex)
    current.add(toIndex, moved)
    _uiState.update { it.copy(checklist = current) }
    saveNow(recordVersion = false)
  }

  private fun scheduleAutoSave() {
    autoSaveJob?.cancel()
    autoSaveJob =
      viewModelScope.launch {
        delay(2500L)
        saveNow(recordVersion = true, summary = "Auto-saved")
      }
  }

  fun saveNow(recordVersion: Boolean = true, summary: String = "Saved") {
    val state = _uiState.value
    if (state.noteId <= 0L || !state.isUnlockedForSession) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true) }
      if (state.isLocked && sessionPassword != null) {
        noteRepository.updateLockedNoteContent(
          noteId = state.noteId,
          password = sessionPassword!!,
          title = state.title,
          contentMarkdown = state.contentMarkdown,
          checklist = state.checklist,
        )
      } else {
        noteRepository.updateNoteContent(
          noteId = state.noteId,
          title = state.title,
          contentMarkdown = state.contentMarkdown,
          checklist = state.checklist,
          notebookId = state.notebookId,
          colorAccent = state.colorAccent,
          reminderAt = state.reminderAt,
          recordVersion = recordVersion,
          versionSummary = summary,
        )
      }
      _uiState.update { it.copy(isSaving = false, lastSavedAt = System.currentTimeMillis()) }
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun setNotebook(notebookId: Long?) {
    _uiState.update { it.copy(notebookId = notebookId) }
    saveNow(recordVersion = false)
  }

  fun setColorAccent(hex: String?) {
    _uiState.update { it.copy(colorAccent = hex) }
    saveNow(recordVersion = false)
  }

  fun togglePin() {
    val state = _uiState.value
    if (state.noteId <= 0L) return
    viewModelScope.launch {
      noteRepository.togglePinned(state.noteId, !state.isPinned)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun toggleFavorite() {
    val state = _uiState.value
    if (state.noteId <= 0L) return
    viewModelScope.launch {
      noteRepository.toggleFavorite(state.noteId, !state.isFavorite)
    }
  }

  fun addTag(tagName: String) {
    val id = _uiState.value.noteId
    if (id <= 0L) return
    viewModelScope.launch {
      noteRepository.addTagToNote(id, tagName)
    }
  }

  fun removeTag(tagId: Long) {
    val id = _uiState.value.noteId
    if (id <= 0L) return
    viewModelScope.launch {
      noteRepository.removeTagFromNote(id, tagId)
    }
  }

  fun attachFromUri(uri: Uri, type: AttachmentType) {
    val id = _uiState.value.noteId
    if (id <= 0L) return
    viewModelScope.launch {
      noteRepository.importAttachmentFromUri(id, uri, type)
    }
  }

  fun toggleAudioRecording() {
    val id = _uiState.value.noteId
    if (id <= 0L) return
    if (audioRecorderPlayer.isRecording) {
      val recorded = audioRecorderPlayer.stopRecording()
      _uiState.update { it.copy(isRecordingAudio = false) }
      if (recorded != null) {
        val (file, duration) = recorded
        viewModelScope.launch {
          noteRepository.registerPrivateAttachmentFile(
            noteId = id,
            file = file,
            type = AttachmentType.AUDIO,
            displayName = file.name,
            mimeType = "audio/mp4",
            durationMs = duration,
          )
        }
      }
    } else {
      val started = audioRecorderPlayer.startRecording() != null
      _uiState.update { it.copy(isRecordingAudio = started) }
    }
  }

  fun togglePlayAudio(attachment: AttachmentEntity) {
    if (_uiState.value.playingAttachmentId == attachment.id) {
      audioRecorderPlayer.stopPlayback()
      _uiState.update { it.copy(playingAttachmentId = null) }
    } else {
      _uiState.update { it.copy(playingAttachmentId = attachment.id) }
      audioRecorderPlayer.playFile(attachment.filePath) {
        _uiState.update { it.copy(playingAttachmentId = null) }
      }
    }
  }

  fun deleteAttachment(attachmentId: Long) {
    viewModelScope.launch {
      noteRepository.deleteAttachment(attachmentId)
    }
  }

  fun setReminder(triggerAtMillis: Long?) {
    val state = _uiState.value
    if (state.noteId <= 0L) return
    _uiState.update { it.copy(reminderAt = triggerAtMillis) }
    if (triggerAtMillis == null) {
      reminderScheduler.cancelReminder(state.noteId)
    } else {
      reminderScheduler.scheduleReminder(state.noteId, state.title, triggerAtMillis)
    }
    saveNow(recordVersion = false)
  }

  suspend fun lockCurrentNote(password: String): Boolean {
    val state = _uiState.value
    if (state.noteId <= 0L) return false
    saveNow(recordVersion = true, summary = "Before encryption")
    val ok = noteRepository.lockNote(state.noteId, password)
    if (ok) {
      sessionPassword = password
      _uiState.update { it.copy(isLocked = true, isUnlockedForSession = true) }
      widgetUpdater.refreshWidgets(context)
    }
    return ok
  }

  suspend fun unlockNoteWithPassword(password: String): Boolean {
    val state = _uiState.value
    val decrypted = noteRepository.decryptLockedNote(state.noteId, password) ?: return false
    sessionPassword = password
    val checklist = noteRepository.parseChecklist(decrypted.checklistJson)
    undoRedoManager.reset(EditorSnapshot(state.title, decrypted.contentMarkdown))
    _uiState.update {
      it.copy(
        contentMarkdown = decrypted.contentMarkdown,
        checklist = checklist,
        isUnlockedForSession = true,
        canUndo = false,
        canRedo = false,
      )
    }
    return true
  }

  suspend fun removeNoteLock(password: String): Boolean {
    val state = _uiState.value
    val ok = noteRepository.removeNoteLock(state.noteId, password)
    if (ok) {
      sessionPassword = null
      _uiState.update { it.copy(isLocked = false, isUnlockedForSession = true) }
      widgetUpdater.refreshWidgets(context)
    }
    return ok
  }

  fun restoreVersion(version: NoteVersionEntity) {
    val id = _uiState.value.noteId
    if (id <= 0L) return
    viewModelScope.launch {
      noteRepository.restoreVersion(id, version)
      val checklist = noteRepository.parseChecklist(version.checklistSnapshot)
      undoRedoManager.reset(EditorSnapshot(version.titleSnapshot, version.contentSnapshot))
      _uiState.update {
        it.copy(
          title = version.titleSnapshot,
          contentMarkdown = version.contentSnapshot,
          checklist = checklist,
          canUndo = false,
          canRedo = false,
        )
      }
    }
  }

  suspend fun exportToUri(format: ExportFormat, destinationUri: Uri): Result<Unit> {
    saveNow(recordVersion = false)
    val details = buildSnapshotNoteWithDetails() ?: return Result.failure(IllegalStateException("Note not loaded"))
    val typeface = getSelectedTypeface()
    return documentExporter.exportNoteToUri(details, _uiState.value.checklist, format, destinationUri, typeface)
  }

  suspend fun prepareShareUri(format: ExportFormat): Result<Uri> {
    saveNow(recordVersion = false)
    val details = buildSnapshotNoteWithDetails() ?: return Result.failure(IllegalStateException("Note not loaded"))
    val typeface = getSelectedTypeface()
    return documentExporter.exportNoteToShareUri(details, _uiState.value.checklist, format, typeface)
  }

  fun buildPlainTextForShare(): String {
    val details = buildSnapshotNoteWithDetails() ?: return _uiState.value.contentMarkdown
    return documentExporter.buildPlainText(details, _uiState.value.checklist)
  }

  private suspend fun getSelectedTypeface(): Typeface? {
    val fontRes = preferencesRepository.preferencesFlow.first().fontChoice.toFontResId() ?: return null
    return runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
  }

  private fun buildSnapshotNoteWithDetails(): NoteWithDetails? {
    val s = _uiState.value
    if (s.noteId <= 0L) return null
    val noteEntity =
      com.example.data.local.NoteEntity(
        id = s.noteId,
        title = s.title,
        contentMarkdown = s.contentMarkdown,
        notebookId = s.notebookId,
        isPinned = s.isPinned,
        isFavorite = s.isFavorite,
        isArchived = s.isArchived,
        isLocked = s.isLocked,
        reminderAt = s.reminderAt,
        colorAccent = s.colorAccent,
        updatedAt = s.lastSavedAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
      )
    val nb = notebooks.value.find { it.id == s.notebookId }
    return NoteWithDetails(noteEntity, nb, s.tags, s.attachments)
  }

  fun runAiAssistant(
    action: AiAction,
    writingStyleOverride: WritingStyle? = null,
    targetLanguage: String = "English",
    question: String = "",
  ) {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(aiLoading = true, aiError = null, aiResponse = null) }
      val style = writingStyleOverride ?: preferencesRepository.preferencesFlow.first().writingStyle
      val result =
        geminiAiClient.runAssistantAction(
          action = action,
          noteTitle = state.title,
          noteContent = state.contentMarkdown,
          writingStyle = style,
          targetLanguage = targetLanguage,
          userQuestion = question,
        )
      when (result) {
        is AiResult.Success ->
          _uiState.update { it.copy(aiLoading = false, aiResponse = result.text) }
        AiResult.MissingApiKey ->
          _uiState.update {
            it.copy(
              aiLoading = false,
              aiError = "No Gemini API key configured. Add your key in Settings -> AI Assistant.",
            )
          }
        AiResult.Offline ->
          _uiState.update {
            it.copy(
              aiLoading = false,
              aiError = "You are offline. AI assistant requires an active internet connection.",
            )
          }
        is AiResult.Error ->
          _uiState.update { it.copy(aiLoading = false, aiError = result.message) }
      }
    }
  }

  fun applyAiSuggestion(action: AiAction, resultText: String) {
    when (action) {
      AiAction.GENERATE_TITLE -> onTitleChanged(resultText.lines().firstOrNull()?.trim() ?: resultText)
      AiAction.GENERATE_TAGS -> {
        resultText
          .split(",", "\n")
          .map { it.trim().removePrefix("#") }
          .filter { it.isNotBlank() }
          .forEach { addTag(it) }
      }
      AiAction.CREATE_TODO -> {
        resultText
          .lines()
          .map { it.trim().removePrefix("- ").removePrefix("* ") }
          .filter { it.isNotBlank() }
          .forEach { addChecklistItem(it) }
      }
      AiAction.REWRITE, AiAction.FIX_GRAMMAR, AiAction.TRANSLATE -> onContentChanged(resultText)
      AiAction.EXPAND -> onContentChanged("${_uiState.value.contentMarkdown}\n\n$resultText".trim())
      AiAction.SUMMARIZE, AiAction.ASK_QUESTION -> {
        onContentChanged("${_uiState.value.contentMarkdown}\n\n> **AI Summary:**\n$resultText".trim())
      }
    }
    clearAiState()
  }

  fun clearAiState() {
    _uiState.update { it.copy(aiResponse = null, aiError = null, aiLoading = false) }
  }

  fun appendVoiceText(dictatedText: String) {
    if (dictatedText.isBlank()) return
    val current = _uiState.value.contentMarkdown
    val updated = if (current.isBlank()) dictatedText else "$current\n$dictatedText"
    onContentChanged(updated)
  }

  override fun onCleared() {
    super.onCleared()
    audioRecorderPlayer.stopPlayback()
    if (audioRecorderPlayer.isRecording) {
      audioRecorderPlayer.stopRecording()
    }
  }
}
