package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttachmentType
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookEntity
import com.example.data.local.TagEntity
import com.example.data.repository.SearchFilter
import com.example.ui.viewmodel.DateRangePreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
  filter: SearchFilter,
  datePreset: DateRangePreset,
  results: List<NoteWithDetails>,
  notebooks: List<NotebookEntity>,
  tags: List<TagEntity>,
  onQueryChange: (String) -> Unit,
  onSelectNotebook: (Long?) -> Unit,
  onSelectTag: (Long?) -> Unit,
  onSelectAttachmentType: (AttachmentType?) -> Unit,
  onSelectDatePreset: (DateRangePreset) -> Unit,
  onToggleIncludeArchived: (Boolean) -> Unit,
  onOpenNote: (Long) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(stringResource(R.string.nav_search)) })

    OutlinedTextField(
      value = filter.query,
      onValueChange = onQueryChange,
      placeholder = { Text(stringResource(R.string.search_hint)) },
      leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
      trailingIcon = {
        if (filter.query.isNotEmpty()) {
          IconButton(onClick = { onQueryChange("") }) {
            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
          }
        }
      },
      singleLine = true,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .testTag("search_query_input"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Attachment & Date filters
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        FilterChip(
          selected = filter.attachmentType == null,
          onClick = { onSelectAttachmentType(null) },
          label = { Text(stringResource(R.string.filter_all)) },
        )
      }
      item {
        FilterChip(
          selected = filter.attachmentType == AttachmentType.IMAGE,
          onClick = {
            onSelectAttachmentType(
              if (filter.attachmentType == AttachmentType.IMAGE) null else AttachmentType.IMAGE
            )
          },
          label = { Text(stringResource(R.string.filter_images)) },
        )
      }
      item {
        FilterChip(
          selected = filter.attachmentType == AttachmentType.AUDIO,
          onClick = {
            onSelectAttachmentType(
              if (filter.attachmentType == AttachmentType.AUDIO) null else AttachmentType.AUDIO
            )
          },
          label = { Text(stringResource(R.string.filter_audio)) },
        )
      }
      item {
        FilterChip(
          selected = filter.attachmentType == AttachmentType.FILE,
          onClick = {
            onSelectAttachmentType(
              if (filter.attachmentType == AttachmentType.FILE) null else AttachmentType.FILE
            )
          },
          label = { Text(stringResource(R.string.filter_files)) },
        )
      }
      item {
        FilterChip(
          selected = filter.includeArchived,
          onClick = { onToggleIncludeArchived(!filter.includeArchived) },
          label = { Text(stringResource(R.string.include_archived)) },
        )
      }
    }

    // Date presets + Notebook + Tag filters
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(
        DateRangePreset.ALL to R.string.filter_all,
        DateRangePreset.TODAY to R.string.filter_today,
        DateRangePreset.LAST_7_DAYS to R.string.filter_7_days,
        DateRangePreset.LAST_30_DAYS to R.string.filter_30_days,
      ).forEach { (preset, labelRes) ->
        item {
          FilterChip(
            selected = datePreset == preset,
            onClick = { onSelectDatePreset(preset) },
            label = { Text(stringResource(labelRes)) },
          )
        }
      }
      items(notebooks, key = { "s_nb_${it.id}" }) { nb ->
        FilterChip(
          selected = filter.notebookId == nb.id,
          onClick = { onSelectNotebook(if (filter.notebookId == nb.id) null else nb.id) },
          label = { Text(nb.name) },
        )
      }
      items(tags, key = { "s_tag_${it.id}" }) { tag ->
        FilterChip(
          selected = filter.tagId == tag.id,
          onClick = { onSelectTag(if (filter.tagId == tag.id) null else tag.id) },
          label = { Text("#${tag.name}") },
        )
      }
    }

    if (results.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = stringResource(R.string.empty_notes_title),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(results, key = { it.note.id }) { item ->
          NoteCard(
            item = item,
            onClick = { onOpenNote(item.note.id) },
            onTogglePin = {},
            onToggleFavorite = {},
            onArchiveToggle = {},
            onTrashOrDelete = {},
          )
        }
      }
    }
  }
}
