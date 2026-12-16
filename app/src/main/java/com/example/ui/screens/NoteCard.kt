package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteWithDetails
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteCard(
  item: NoteWithDetails,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleFavorite: () -> Unit,
  onArchiveToggle: () -> Unit,
  onTrashOrDelete: () -> Unit,
  onRestore: (() -> Unit)? = null,
  showDragHandle: Boolean = false,
  dragModifier: Modifier = Modifier,
  modifier: Modifier = Modifier,
) {
  val note = item.note
  var menuExpanded by remember { mutableStateOf(false) }
  val formattedDate = remember(note.updatedAt) {
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(note.updatedAt))
  }

  ElevatedCard(
    modifier =
      modifier
        .fillMaxWidth()
        .testTag("note_card_${note.id}")
        .clickable(onClick = onClick),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (note.isPinned) 4.dp else 1.dp),
    colors =
      CardDefaults.elevatedCardColors(
        containerColor =
          if (note.isPinned) MaterialTheme.colorScheme.surfaceContainerHigh
          else MaterialTheme.colorScheme.surfaceContainerLow
      ),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (showDragHandle) {
          Icon(
            imageVector = Icons.Filled.DragHandle,
            contentDescription = stringResource(R.string.drag_reorder_hint),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = dragModifier.padding(end = 10.dp).size(22.dp),
          )
        }
        if (note.isPinned) {
          Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = stringResource(R.string.pinned),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
        }
        if (note.isLocked) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = stringResource(R.string.locked_note_preview),
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
          text = note.title.ifBlank { stringResource(R.string.untitled_note) },
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (note.isFavorite) {
          IconButton(onClick = onToggleFavorite) {
            Icon(
              imageVector = Icons.Filled.Favorite,
              contentDescription = stringResource(R.string.unfavorite),
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Box {
          IconButton(onClick = { menuExpanded = true }) {
            Icon(
              imageVector = Icons.Filled.MoreVert,
              contentDescription = "Note options",
              modifier = Modifier.size(20.dp),
            )
          }
          DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            if (onRestore != null) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.restore)) },
                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onRestore()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_forever)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onTrashOrDelete()
                },
              )
            } else {
              DropdownMenuItem(
                text = {
                  Text(if (note.isPinned) stringResource(R.string.unpin) else stringResource(R.string.pin))
                },
                leadingIcon = {
                  Icon(
                    if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = null,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onTogglePin()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (note.isFavorite) stringResource(R.string.unfavorite)
                    else stringResource(R.string.favorite)
                  )
                },
                leadingIcon = {
                  Icon(
                    if (note.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onToggleFavorite()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (note.isArchived) stringResource(R.string.unarchive)
                    else stringResource(R.string.archive)
                  )
                },
                leadingIcon = {
                  Icon(
                    if (note.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = null,
                  )
                },
                onClick = {
                  menuExpanded = false
                  onArchiveToggle()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.move_to_trash)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onTrashOrDelete()
                },
              )
            }
          }
        }
      }

      val previewText =
        if (note.isLocked) stringResource(R.string.locked_note_preview)
        else note.contentMarkdown.replace(Regex("[#*`>~]"), "").trim()

      if (previewText.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = previewText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.height(10.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        item.notebook?.let { nb ->
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = nb.name,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        item.tags.take(3).forEach { tag ->
          Surface(
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          ) {
            Text(
              text = "#${tag.name}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        if (item.attachments.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(13.dp))
              Spacer(modifier = Modifier.width(3.dp))
              Text("${item.attachments.size}", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
        if (note.reminderAt != null && note.reminderAt > System.currentTimeMillis()) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
              Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(13.dp))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = formattedDate,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
      )
    }
  }
}
