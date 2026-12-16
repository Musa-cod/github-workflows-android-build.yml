package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookEntity
import com.example.data.local.TagEntity
import com.example.data.preferences.NoteSortOrder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesListScreen(
  notes: List<NoteWithDetails>,
  notebooks: List<NotebookEntity>,
  tags: List<TagEntity>,
  selectedNotebookId: Long?,
  selectedTagId: Long?,
  sortOrder: NoteSortOrder,
  onSelectNotebook: (Long?) -> Unit,
  onSelectTag: (Long?) -> Unit,
  onSortOrderChanged: (NoteSortOrder) -> Unit,
  onCreateNote: () -> Unit,
  onVoiceNoteDictate: () -> Unit,
  onOpenNote: (Long) -> Unit,
  onTogglePin: (Long, Boolean) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onArchiveNote: (Long) -> Unit,
  onTrashNote: (Long) -> Unit,
  onReorderNotes: (List<Long>) -> Unit,
  onLockVaultNow: (() -> Unit)? = null,
) {
  var sortMenuExpanded by remember { mutableStateOf(false) }
  var localOrderedNotes by remember(notes) { mutableStateOf(notes) }
  var draggingIndex by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
        },
        actions = {
          if (onLockVaultNow != null) {
            IconButton(
              onClick = onLockVaultNow,
              modifier = Modifier.testTag("lock_vault_now_button"),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.lock_title))
            }
          }
          Box {
            IconButton(
              onClick = { sortMenuExpanded = true },
              modifier = Modifier.testTag("sort_notes_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort_by))
            }
            DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
              listOf(
                NoteSortOrder.UPDATED_DESC to R.string.sort_updated,
                NoteSortOrder.CREATED_DESC to R.string.sort_created,
                NoteSortOrder.TITLE_ASC to R.string.sort_title,
                NoteSortOrder.CUSTOM to R.string.sort_custom,
              ).forEach { (order, labelRes) ->
                DropdownMenuItem(
                  text = { Text(stringResource(labelRes)) },
                  onClick = {
                    sortMenuExpanded = false
                    onSortOrderChanged(order)
                  },
                )
              }
            }
          }
        },
      )

      if (notebooks.isNotEmpty() || tags.isNotEmpty()) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item {
            FilterChip(
              selected = selectedNotebookId == null && selectedTagId == null,
              onClick = {
                onSelectNotebook(null)
                onSelectTag(null)
              },
              label = { Text(stringResource(R.string.all_notes)) },
            )
          }
          items(notebooks, key = { "nb_${it.id}" }) { nb ->
            FilterChip(
              selected = selectedNotebookId == nb.id,
              onClick = { onSelectNotebook(if (selectedNotebookId == nb.id) null else nb.id) },
              label = { Text(nb.name) },
            )
          }
          items(tags, key = { "tag_${it.id}" }) { tag ->
            FilterChip(
              selected = selectedTagId == tag.id,
              onClick = { onSelectTag(if (selectedTagId == tag.id) null else tag.id) },
              label = { Text("#${tag.name}") },
            )
          }
        }
      }

      if (localOrderedNotes.isEmpty()) {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_empty_notes_1797415648865),
            contentDescription = stringResource(R.string.empty_notes_title),
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(190.dp)
                .clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop,
          )
          Spacer(modifier = Modifier.height(20.dp))
          Text(
            text = stringResource(R.string.empty_notes_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.empty_notes_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          itemsIndexed(localOrderedNotes, key = { _, item -> item.note.id }) { index, item ->
            val isDragging = index == draggingIndex
            val dragModifier =
              Modifier.pointerInput(localOrderedNotes.size) {
                detectDragGesturesAfterLongPress(
                  onDragStart = {
                    draggingIndex = index
                    dragOffsetY = 0f
                  },
                  onDragEnd = {
                    draggingIndex = -1
                    dragOffsetY = 0f
                    onReorderNotes(localOrderedNotes.map { it.note.id })
                  },
                  onDragCancel = {
                    draggingIndex = -1
                    dragOffsetY = 0f
                  },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    dragOffsetY += dragAmount.y
                    val threshold = 110f
                    if (dragOffsetY > threshold && draggingIndex in 0 until localOrderedNotes.lastIndex) {
                      val list = localOrderedNotes.toMutableList()
                      val moved = list.removeAt(draggingIndex)
                      list.add(draggingIndex + 1, moved)
                      localOrderedNotes = list
                      draggingIndex++
                      dragOffsetY = 0f
                    } else if (dragOffsetY < -threshold && draggingIndex > 0) {
                      val list = localOrderedNotes.toMutableList()
                      val moved = list.removeAt(draggingIndex)
                      list.add(draggingIndex - 1, moved)
                      localOrderedNotes = list
                      draggingIndex--
                      dragOffsetY = 0f
                    }
                  },
                )
              }

            NoteCard(
              item = item,
              onClick = { onOpenNote(item.note.id) },
              onTogglePin = { onTogglePin(item.note.id, item.note.isPinned) },
              onToggleFavorite = { onToggleFavorite(item.note.id, item.note.isFavorite) },
              onArchiveToggle = { onArchiveNote(item.note.id) },
              onTrashOrDelete = { onTrashNote(item.note.id) },
              showDragHandle = sortOrder == NoteSortOrder.CUSTOM || localOrderedNotes.size > 1,
              dragModifier = dragModifier,
              modifier =
                Modifier
                  .zIndex(if (isDragging) 1f else 0f)
                  .graphicsLayer {
                    translationY = if (isDragging) dragOffsetY else 0f
                    scaleX = if (isDragging) 1.02f else 1f
                    scaleY = if (isDragging) 1.02f else 1f
                  },
            )
          }
        }
      }
    }

    Column(
      horizontalAlignment = Alignment.End,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
    ) {
      SmallFloatingActionButton(
        onClick = onVoiceNoteDictate,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.testTag("voice_note_fab"),
      ) {
        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.voice_note_dictate))
      }
      ExtendedFloatingActionButton(
        onClick = onCreateNote,
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.new_note)) },
        modifier = Modifier.testTag("new_note_fab"),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
  notes: List<NoteWithDetails>,
  onOpenNote: (Long) -> Unit,
  onTogglePin: (Long, Boolean) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onArchiveNote: (Long) -> Unit,
  onTrashNote: (Long) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(stringResource(R.string.nav_favorites)) })
    if (notes.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = stringResource(R.string.empty_notes_subtitle),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(32.dp),
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(notes, key = { it.note.id }) { item ->
          NoteCard(
            item = item,
            onClick = { onOpenNote(item.note.id) },
            onTogglePin = { onTogglePin(item.note.id, item.note.isPinned) },
            onToggleFavorite = { onToggleFavorite(item.note.id, item.note.isFavorite) },
            onArchiveToggle = { onArchiveNote(item.note.id) },
            onTrashOrDelete = { onTrashNote(item.note.id) },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveAndTrashScreen(
  archivedNotes: List<NoteWithDetails>,
  deletedNotes: List<NoteWithDetails>,
  onOpenNote: (Long) -> Unit,
  onUnarchiveNote: (Long) -> Unit,
  onTrashNote: (Long) -> Unit,
  onRestoreFromTrash: (Long) -> Unit,
  onPermanentDelete: (Long) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(stringResource(R.string.nav_archive)) })
    TabRow(selectedTabIndex = selectedTab) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("${stringResource(R.string.nav_archive)} (${archivedNotes.size})") },
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("${stringResource(R.string.nav_trash)} (${deletedNotes.size})") },
      )
    }

    val list = if (selectedTab == 0) archivedNotes else deletedNotes
    if (list.isEmpty()) {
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
      ) {
        items(list, key = { it.note.id }) { item ->
          NoteCard(
            item = item,
            onClick = { onOpenNote(item.note.id) },
            onTogglePin = {},
            onToggleFavorite = {},
            onArchiveToggle = { onUnarchiveNote(item.note.id) },
            onTrashOrDelete = {
              if (selectedTab == 0) onTrashNote(item.note.id) else onPermanentDelete(item.note.id)
            },
            onRestore = if (selectedTab == 1) ({ onRestoreFromTrash(item.note.id) }) else null,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebooksScreen(
  notebooks: List<NotebookEntity>,
  tags: List<TagEntity>,
  onCreateNotebook: (String, Long?, String) -> Unit,
  onRenameNotebook: (NotebookEntity, String) -> Unit,
  onDeleteNotebook: (NotebookEntity) -> Unit,
  onOpenNotebookNotes: (Long) -> Unit,
  onOpenTagNotes: (Long) -> Unit,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var renamingNotebook by remember { mutableStateOf<NotebookEntity?>(null) }

  val flattenedTree = remember(notebooks) { buildNotebookTreeList(notebooks) }

  Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      TopAppBar(
        title = { Text(stringResource(R.string.nav_notebooks)) },
        actions = {
          IconButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier.testTag("create_notebook_button"),
          ) {
            Icon(Icons.Filled.CreateNewFolder, contentDescription = stringResource(R.string.create_notebook))
          }
        },
      )

      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(flattenedTree, key = { it.first.id }) { (nb, depth) ->
          val accent = runCatching { Color(android.graphics.Color.parseColor(nb.colorHex)) }
            .getOrDefault(MaterialTheme.colorScheme.primary)
          ElevatedCard(
            onClick = { onOpenNotebookNotes(nb.id) },
            modifier = Modifier.fillMaxWidth().padding(start = (depth * 20).dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(14.dp),
            ) {
              if (depth > 0) {
                Icon(
                  Icons.Filled.SubdirectoryArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
              }
              Box(
                modifier = Modifier.size(12.dp).clip(CircleShape).background(accent)
              )
              Spacer(modifier = Modifier.width(10.dp))
              Icon(Icons.Filled.Folder, contentDescription = null, tint = accent)
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = nb.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { renamingNotebook = nb }) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { onDeleteNotebook(nb) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        if (tags.isNotEmpty()) {
          item {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.tags),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(tags, key = { it.id }) { tag ->
                FilterChip(
                  selected = false,
                  onClick = { onOpenTagNotes(tag.id) },
                  label = { Text("#${tag.name}") },
                )
              }
            }
          }
        }
      }
    }

    if (showCreateDialog) {
      var name by remember { mutableStateOf("") }
      var parentId by remember { mutableStateOf<Long?>(null) }
      var colorHex by remember { mutableStateOf("#1B263B") }
      AlertDialog(
        onDismissRequest = { showCreateDialog = false },
        title = { Text(stringResource(R.string.create_notebook)) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text(stringResource(R.string.notebook_name)) },
              singleLine = true,
            )
            if (notebooks.isNotEmpty()) {
              Text(
                text = stringResource(R.string.parent_notebook_optional),
                style = MaterialTheme.typography.labelMedium,
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                  FilterChip(
                    selected = parentId == null,
                    onClick = { parentId = null },
                    label = { Text(stringResource(R.string.no_parent_root)) },
                  )
                }
                items(notebooks) { nb ->
                  FilterChip(
                    selected = parentId == nb.id,
                    onClick = { parentId = nb.id },
                    label = { Text(nb.name) },
                  )
                }
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("#1B263B", "#2A9D8F", "#E0A458", "#9B2226", "#5A4E7C").forEach { hex ->
                FilterChip(
                  selected = colorHex == hex,
                  onClick = { colorHex = hex },
                  label = {
                    Box(
                      modifier =
                        Modifier
                          .size(16.dp)
                          .clip(CircleShape)
                          .background(Color(android.graphics.Color.parseColor(hex)))
                    )
                  },
                )
              }
            }
          }
        },
        confirmButton = {
          TextButton(
            onClick = {
              if (name.isNotBlank()) {
                onCreateNotebook(name, parentId, colorHex)
                showCreateDialog = false
              }
            }
          ) {
            Text(stringResource(R.string.save))
          }
        },
        dismissButton = {
          TextButton(onClick = { showCreateDialog = false }) { Text(stringResource(R.string.cancel)) }
        },
      )
    }

    renamingNotebook?.let { target ->
      var updatedName by remember(target.id) { mutableStateOf(target.name) }
      AlertDialog(
        onDismissRequest = { renamingNotebook = null },
        title = { Text(stringResource(R.string.notebook_name)) },
        text = {
          OutlinedTextField(
            value = updatedName,
            onValueChange = { updatedName = it },
            singleLine = true,
          )
        },
        confirmButton = {
          TextButton(
            onClick = {
              if (updatedName.isNotBlank()) {
                onRenameNotebook(target, updatedName)
                renamingNotebook = null
              }
            }
          ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
          TextButton(onClick = { renamingNotebook = null }) { Text(stringResource(R.string.cancel)) }
        },
      )
    }
  }
}

private fun buildNotebookTreeList(notebooks: List<NotebookEntity>): List<Pair<NotebookEntity, Int>> {
  val childrenMap = notebooks.groupBy { it.parentId }
  val result = mutableListOf<Pair<NotebookEntity, Int>>()
  val visited = mutableSetOf<Long>()
  fun dfs(parentId: Long?, depth: Int) {
    childrenMap[parentId].orEmpty().forEach { nb ->
      if (visited.add(nb.id)) {
        result += nb to depth
        dfs(nb.id, depth + 1)
      }
    }
  }
  dfs(null, 0)
  // Fallback for any orphaned sub-folders
  notebooks.forEach { if (it.id !in visited) result += it to 0 }
  return result
}
