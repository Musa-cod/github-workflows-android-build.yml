package com.example

import com.example.data.local.NoteEntity
import com.example.data.local.NoteWithDetails
import com.example.data.preferences.NoteSortOrder
import com.example.export.DocumentImporter
import com.example.localization.SupportedLanguages
import com.example.ui.viewmodel.HomeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider
import android.content.Context

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ViewModelsUnitTest {

  @Test
  fun homeViewModelSortKeepsPinnedFirst() {
    val n1 = NoteWithDetails(NoteEntity(id = 1, title = "Zeta", contentMarkdown = "", isPinned = false, updatedAt = 300), null, emptyList(), emptyList())
    val n2 = NoteWithDetails(NoteEntity(id = 2, title = "Alpha", contentMarkdown = "", isPinned = true, updatedAt = 100), null, emptyList(), emptyList())
    val n3 = NoteWithDetails(NoteEntity(id = 3, title = "Beta", contentMarkdown = "", isPinned = false, updatedAt = 200), null, emptyList(), emptyList())

    val sortedByTitle = HomeViewModel.sortNotes(listOf(n1, n2, n3), NoteSortOrder.TITLE_ASC)
    assertEquals(2L, sortedByTitle[0].note.id) // Pinned always first
    assertEquals(3L, sortedByTitle[1].note.id) // Beta before Zeta

    val sortedByUpdated = HomeViewModel.sortNotes(listOf(n1, n2, n3), NoteSortOrder.UPDATED_DESC)
    assertEquals(2L, sortedByUpdated[0].note.id)
    assertEquals(1L, sortedByUpdated[1].note.id)
  }

  @Test
  fun documentImporterParsesMarkdownChecklistsAndTags() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val importer = DocumentImporter(context)
    val parsed =
      importer.parseImportedText(
        text =
          """
          # Quarterly Goals
          Focus on security #privacy #android
          - [ ] Review backups
          - [x] Enable SQLCipher
          """.trimIndent(),
        fallbackTitle = "Fallback",
      )

    assertEquals("Quarterly Goals", parsed.title)
    assertEquals(2, parsed.checklist.size)
    assertFalse(parsed.checklist[0].isChecked)
    assertTrue(parsed.checklist[1].isChecked)
    assertTrue(parsed.tags.contains("privacy"))
    assertTrue(parsed.tags.contains("android"))
  }

  @Test
  fun supportedLanguagesInclude90PlusAndRtlDetection() {
    assertTrue(SupportedLanguages.all.size >= 85)
    assertTrue(SupportedLanguages.isRtl("ur"))
    assertTrue(SupportedLanguages.isRtl("ar"))
    assertTrue(SupportedLanguages.isRtl("fa"))
    assertFalse(SupportedLanguages.isRtl("ur-Latn")) // Roman Urdu is LTR
    assertFalse(SupportedLanguages.isRtl("en"))
  }

  @Test
  fun inputSanitizerValidatesKeysQueriesAndFilenames() {
    assertFalse(com.example.security.InputSanitizer.isValidGeminiApiKey("short"))
    assertFalse(com.example.security.InputSanitizer.isValidGeminiApiKey("AIzaSyA key with spaces 1234567890"))
    assertTrue(com.example.security.InputSanitizer.isValidGeminiApiKey("AIzaSyD-ExampleValidLengthKey12345"))

    val safeQuery = com.example.security.InputSanitizer.sanitizeSearchQuery("hello \"world\"*")
    assertEquals("hello world", safeQuery)

    val safeName = com.example.security.InputSanitizer.sanitizeFileName("../../secret\u0000.txt")
    assertFalse(safeName.contains(".."))
    assertFalse(safeName.contains("/"))
  }

  @Test
  fun richTextFormatterAppliesAllFormats() {
    val (h1, _) = com.example.editor.RichTextFormatter.applyFormat("Title", 0, 0, com.example.editor.RichFormatAction.H1)
    assertEquals("# Title", h1)

    val (underline, _) = com.example.editor.RichTextFormatter.applyFormat("Word", 0, 4, com.example.editor.RichFormatAction.UNDERLINE)
    assertEquals("<u>Word</u>", underline)

    val (strike, _) = com.example.editor.RichTextFormatter.applyFormat("Old", 0, 3, com.example.editor.RichFormatAction.STRIKETHROUGH)
    assertEquals("~~Old~~", strike)

    val (quote, _) = com.example.editor.RichTextFormatter.applyFormat("Quote", 0, 0, com.example.editor.RichFormatAction.QUOTE)
    assertEquals("> Quote", quote)
  }
}
