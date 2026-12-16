package com.example.export

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.ChecklistItem
import com.example.security.InputSanitizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedNoteData(
  val title: String,
  val contentMarkdown: String,
  val checklist: List<ChecklistItem>,
  val tags: List<String>,
)

/**
 * Imports .txt and .md documents via Storage Access Framework and safely parses headings,
 * checklist lines (- [ ] / - [x]), and inline hashtags.
 */
@Singleton
class DocumentImporter @Inject constructor(
  @param:ApplicationContext private val context: Context,
) {
  suspend fun importFromUri(uri: Uri): Result<ImportedNoteData> =
    withContext(Dispatchers.IO) {
      runCatching {
        val rawText =
          context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
          } ?: error("Unable to read selected file")

        val sanitized = InputSanitizer.sanitizeContent(rawText)
        val fileName = queryFileName(uri)?.substringBeforeLast('.') ?: "Imported Note"
        parseImportedText(sanitized, fallbackTitle = fileName)
      }
    }

  fun parseImportedText(text: String, fallbackTitle: String): ImportedNoteData {
    val lines = text.lines()
    var title = InputSanitizer.sanitizeTitle(fallbackTitle)
    val contentLines = mutableListOf<String>()
    val checklist = mutableListOf<ChecklistItem>()
    val tags = linkedSetOf<String>()

    var consumedFirstHeading = false
    for (line in lines) {
      val trimmed = line.trim()
      if (!consumedFirstHeading && trimmed.startsWith("# ")) {
        val candidateTitle = InputSanitizer.sanitizeTitle(trimmed.removePrefix("# "))
        if (candidateTitle.isNotBlank()) {
          title = candidateTitle
          consumedFirstHeading = true
          continue
        }
      }
      when {
        trimmed.startsWith("- [ ] ") -> {
          checklist += ChecklistItem(UUID.randomUUID().toString(), trimmed.removePrefix("- [ ] "), false)
        }
        trimmed.startsWith("- [x] ", ignoreCase = true) -> {
          checklist += ChecklistItem(UUID.randomUUID().toString(), trimmed.drop(6), true)
        }
        else -> {
          contentLines += line
        }
      }
      Regex("#([A-Za-z0-9_\\-]{2,30})").findAll(line).forEach { match ->
        val clean = InputSanitizer.sanitizeTag(match.groupValues[1])
        if (clean.isNotBlank()) tags += clean
      }
    }

    return ImportedNoteData(
      title = title.ifBlank { "Imported Note" },
      contentMarkdown = contentLines.joinToString("\n").trim(),
      checklist = checklist,
      tags = tags.toList(),
    )
  }

  private fun queryFileName(uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
      ?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) return cursor.getString(idx)
        }
      }
    return uri.lastPathSegment
  }
}
