package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookEntity
import com.example.data.local.TagEntity
import com.example.data.preferences.NoteSortOrder
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.NoteRepository
import com.example.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val noteRepository: NoteRepository,
  private val preferencesRepository: PreferencesRepository,
  private val widgetUpdater: WidgetUpdater,
) : ViewModel() {

  private val _selectedNotebookId = MutableStateFlow<Long?>(null)
  val selectedNotebookId: StateFlow<Long?> = _selectedNotebookId.asStateFlow()

  private val _selectedTagId = MutableStateFlow<Long?>(null)
  val selectedTagId: StateFlow<Long?> = _selectedTagId.asStateFlow()

  val notebooks: StateFlow<List<NotebookEntity>> =
    noteRepository.observeAllNotebooks().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val tags: StateFlow<List<TagEntity>> =
    noteRepository.observeAllTags().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val sortOrder: StateFlow<NoteSortOrder> =
    combine(preferencesRepository.preferencesFlow) { array -> array[0].noteSortOrder }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NoteSortOrder.UPDATED_DESC,
      )

  val activeNotes: StateFlow<List<NoteWithDetails>> =
    combine(
      noteRepository.observeActiveNotes(),
      _selectedNotebookId,
      _selectedTagId,
      sortOrder,
    ) { notes, notebookId, tagId, order ->
      val filtered =
        notes.filter { item ->
          (notebookId == null || item.note.notebookId == notebookId) &&
            (tagId == null || item.tags.any { it.id == tagId })
        }
      sortNotes(filtered, order)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val favoriteNotes: StateFlow<List<NoteWithDetails>> =
    noteRepository.observeFavoriteNotes().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val archivedNotes: StateFlow<List<NoteWithDetails>> =
    noteRepository.observeArchivedNotes().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val deletedNotes: StateFlow<List<NoteWithDetails>> =
    noteRepository.observeDeletedNotes().stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  fun selectNotebookFilter(notebookId: Long?) {
    _selectedNotebookId.value = notebookId
  }

  fun selectTagFilter(tagId: Long?) {
    _selectedTagId.value = tagId
  }

  fun setSortOrder(order: NoteSortOrder) {
    viewModelScope.launch {
      preferencesRepository.setNoteSortOrder(order)
    }
  }

  suspend fun createQuickNote(
    title: String = "",
    content: String = "",
    notebookId: Long? = _selectedNotebookId.value,
  ): Long {
    val id = noteRepository.createNote(title = title, contentMarkdown = content, notebookId = notebookId)
    widgetUpdater.refreshWidgets(context)
    return id
  }

  fun togglePin(noteId: Long, currentlyPinned: Boolean) {
    viewModelScope.launch {
      noteRepository.togglePinned(noteId, !currentlyPinned)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun toggleFavorite(noteId: Long, currentlyFavorite: Boolean) {
    viewModelScope.launch {
      noteRepository.toggleFavorite(noteId, !currentlyFavorite)
    }
  }

  fun archiveNote(noteId: Long, archived: Boolean) {
    viewModelScope.launch {
      noteRepository.setArchived(noteId, archived)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun moveToTrash(noteId: Long) {
    viewModelScope.launch {
      noteRepository.moveToTrash(noteId)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun restoreFromTrash(noteId: Long) {
    viewModelScope.launch {
      noteRepository.restoreFromTrash(noteId)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun permanentlyDelete(noteId: Long) {
    viewModelScope.launch {
      noteRepository.permanentlyDeleteNote(noteId)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun reorderNotes(orderedNoteIds: List<Long>) {
    viewModelScope.launch {
      preferencesRepository.setNoteSortOrder(NoteSortOrder.CUSTOM)
      noteRepository.updateNoteOrders(orderedNoteIds)
      widgetUpdater.refreshWidgets(context)
    }
  }

  fun createNotebook(name: String, parentId: Long? = null, colorHex: String = "#1B263B") {
    viewModelScope.launch {
      runCatching { noteRepository.createNotebook(name, parentId, colorHex) }
    }
  }

  fun renameNotebook(notebook: NotebookEntity, newName: String) {
    viewModelScope.launch {
      noteRepository.renameNotebook(notebook, newName)
    }
  }

  fun deleteNotebook(notebook: NotebookEntity) {
    viewModelScope.launch {
      if (_selectedNotebookId.value == notebook.id) {
        _selectedNotebookId.value = null
      }
      noteRepository.deleteNotebook(notebook)
    }
  }

  companion object {
    fun sortNotes(notes: List<NoteWithDetails>, order: NoteSortOrder): List<NoteWithDetails> {
      return when (order) {
        NoteSortOrder.UPDATED_DESC ->
          notes.sortedWith(compareByDescending<NoteWithDetails> { it.note.isPinned }.thenByDescending { it.note.updatedAt })
        NoteSortOrder.CREATED_DESC ->
          notes.sortedWith(compareByDescending<NoteWithDetails> { it.note.isPinned }.thenByDescending { it.note.createdAt })
        NoteSortOrder.TITLE_ASC ->
          notes.sortedWith(
            compareByDescending<NoteWithDetails> { it.note.isPinned }
              .thenBy { it.note.title.lowercase() }
          )
        NoteSortOrder.CUSTOM ->
          notes.sortedWith(
            compareByDescending<NoteWithDetails> { it.note.isPinned }
              .thenBy { it.note.sortOrder }
              .thenByDescending { it.note.updatedAt }
          )
      }
    }
  }
}
