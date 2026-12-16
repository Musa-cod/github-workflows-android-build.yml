package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AttachmentType
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookEntity
import com.example.data.local.TagEntity
import com.example.data.repository.NoteRepository
import com.example.data.repository.SearchFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class DateRangePreset(val daysBack: Long?) {
  ALL(null),
  TODAY(1L),
  LAST_7_DAYS(7L),
  LAST_30_DAYS(30L),
}

@HiltViewModel
class SearchViewModel @Inject constructor(
  private val noteRepository: NoteRepository,
) : ViewModel() {

  private val _filter = MutableStateFlow(SearchFilter())
  val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

  private val _datePreset = MutableStateFlow(DateRangePreset.ALL)
  val datePreset: StateFlow<DateRangePreset> = _datePreset.asStateFlow()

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

  @OptIn(ExperimentalCoroutinesApi::class)
  val results: StateFlow<List<NoteWithDetails>> =
    _filter
      .flatMapLatest { noteRepository.searchNotes(it) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  fun setQuery(query: String) {
    _filter.update { it.copy(query = query) }
  }

  fun setNotebook(notebookId: Long?) {
    _filter.update { it.copy(notebookId = notebookId) }
  }

  fun setTag(tagId: Long?) {
    _filter.update { it.copy(tagId = tagId) }
  }

  fun setAttachmentType(type: AttachmentType?) {
    _filter.update { it.copy(attachmentType = type) }
  }

  fun setDatePreset(preset: DateRangePreset) {
    _datePreset.value = preset
    val fromMillis =
      preset.daysBack?.let { days ->
        System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
      }
    _filter.update { it.copy(fromDateMillis = fromMillis) }
  }

  fun setIncludeArchived(include: Boolean) {
    _filter.update { it.copy(includeArchived = include) }
  }
}
