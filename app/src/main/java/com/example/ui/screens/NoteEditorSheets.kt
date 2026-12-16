package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiAction
import com.example.data.local.NoteVersionEntity
import com.example.data.local.NotebookEntity
import com.example.data.preferences.WritingStyle
import com.example.export.ExportFormat
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantBottomSheet(
  defaultWritingStyle: WritingStyle,
  isLoading: Boolean,
  aiResponse: String?,
  aiError: String?,
  onRunAction: (AiAction, WritingStyle, String, String) -> Unit,
  onApplyResponse: (AiAction, String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedStyle by remember { mutableStateOf(defaultWritingStyle) }
  var targetLanguage by remember { mutableStateOf("Urdu") }
  var questionInput by remember { mutableStateOf("") }
  var lastTriggeredAction by remember { mutableStateOf(AiAction.SUMMARIZE) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.ai_assistant),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }

      Text(
        text = stringResource(R.string.writing_style),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        WritingStyle.entries.forEach { style ->
          FilterChip(
            selected = selectedStyle == style,
            onClick = { selectedStyle = style },
            label = { Text(style.displayName) },
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          AiAction.SUMMARIZE to R.string.ai_summarize,
          AiAction.REWRITE to R.string.ai_rewrite,
          AiAction.EXPAND to R.string.ai_expand,
          AiAction.FIX_GRAMMAR to R.string.ai_fix_grammar,
          AiAction.GENERATE_TITLE to R.string.ai_generate_title,
          AiAction.GENERATE_TAGS to R.string.ai_generate_tags,
          AiAction.CREATE_TODO to R.string.ai_create_todo,
        ).forEach { (action, labelRes) ->
          OutlinedButton(
            onClick = {
              lastTriggeredAction = action
              onRunAction(action, selectedStyle, targetLanguage, "")
            },
            enabled = !isLoading,
          ) {
            Text(stringResource(labelRes))
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = targetLanguage,
          onValueChange = { targetLanguage = it },
          label = { Text(stringResource(R.string.ai_translate)) },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = {
            lastTriggeredAction = AiAction.TRANSLATE
            onRunAction(AiAction.TRANSLATE, selectedStyle, targetLanguage, "")
          },
          enabled = !isLoading && targetLanguage.isNotBlank(),
          modifier = Modifier.padding(top = 8.dp),
        ) {
          Text(stringResource(R.string.ai_translate))
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = questionInput,
          onValueChange = { questionInput = it },
          placeholder = { Text(stringResource(R.string.ai_ask_placeholder)) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("ai_question_input"),
        )
        Button(
          onClick = {
            lastTriggeredAction = AiAction.ASK_QUESTION
            onRunAction(AiAction.ASK_QUESTION, selectedStyle, targetLanguage, questionInput)
          },
          enabled = !isLoading && questionInput.isNotBlank(),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          Text("Ask")
        }
      }

      if (isLoading) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      aiError?.let { errMsg ->
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errMsg,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      aiResponse?.let { replyText ->
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(text = replyText, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Button(
              onClick = { onApplyResponse(lastTriggeredAction, replyText) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(stringResource(R.string.ai_apply))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistoryBottomSheet(
  versions: List<NoteVersionEntity>,
  onRestoreVersion: (NoteVersionEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.History, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.version_history),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
        items(versions, key = { it.id }) { ver ->
          val formatted =
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
              .format(Date(ver.createdAt))
          ListItem(
            headlineContent = {
              Text(ver.titleSnapshot.ifBlank { stringResource(R.string.untitled_note) })
            },
            supportingContent = {
              Text("$formatted • ${ver.changeSummary}\n${ver.contentSnapshot.take(90)}")
            },
            trailingContent = {
              TextButton(
                onClick = {
                  onRestoreVersion(ver)
                  onDismiss()
                }
              ) {
                Text(stringResource(R.string.restore))
              }
            },
          )
          HorizontalDivider()
        }
      }
      Spacer(modifier = Modifier.height(20.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndShareSheet(
  onExportFormat: (ExportFormat) -> Unit,
  onShareText: () -> Unit,
  onSharePdf: () -> Unit,
  onShareImage: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(R.string.export_note),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(
          ExportFormat.PDF,
          ExportFormat.TXT,
          ExportFormat.MARKDOWN,
          ExportFormat.DOCX,
        ).forEach { fmt ->
          OutlinedButton(
            onClick = {
              onDismiss()
              onExportFormat(fmt)
            },
            modifier = Modifier.weight(1f),
          ) {
            Text(fmt.extension.uppercase())
          }
        }
      }
      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
      Text(
        text = stringResource(R.string.share_note),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      ListItem(
        headlineContent = { Text(stringResource(R.string.share_as_text)) },
        leadingContent = { Icon(Icons.Filled.Share, contentDescription = null) },
        trailingContent = {
          TextButton(onClick = { onDismiss(); onShareText() }) { Text("Share") }
        },
      )
      ListItem(
        headlineContent = { Text(stringResource(R.string.share_as_pdf)) },
        leadingContent = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
        trailingContent = {
          TextButton(onClick = { onDismiss(); onSharePdf() }) { Text("Share") }
        },
      )
      ListItem(
        headlineContent = { Text(stringResource(R.string.share_as_image)) },
        leadingContent = { Icon(Icons.Filled.Image, contentDescription = null) },
        trailingContent = {
          TextButton(onClick = { onDismiss(); onShareImage() }) { Text("Share") }
        },
      )
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun NotePasswordDialog(
  title: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var password by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text(stringResource(R.string.note_password_prompt)) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
      )
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (password.length >= 4) onConfirm(password)
        }
      ) {
        Text(stringResource(R.string.confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
    },
  )
}

@Composable
fun NotebookSelectorDialog(
  notebooks: List<NotebookEntity>,
  selectedNotebookId: Long?,
  onSelect: (Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.nav_notebooks)) },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
        item {
          TextButton(
            onClick = {
              onSelect(null)
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                stringResource(R.string.no_parent_root) +
                  if (selectedNotebookId == null) " ✓" else "",
              modifier = Modifier.weight(1f),
            )
          }
        }
        items(notebooks, key = { it.id }) { nb ->
          TextButton(
            onClick = {
              onSelect(nb.id)
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Filled.Folder, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = nb.name + if (selectedNotebookId == nb.id) " ✓" else "",
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
    },
  )
}
