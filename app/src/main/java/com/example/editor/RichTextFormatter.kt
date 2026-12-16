package com.example.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

data class EditorSnapshot(
  val title: String,
  val content: String,
)

/**
 * Deterministic undo/redo stack for the note editor.
 */
class UndoRedoManager(private val maxHistory: Int = 80) {
  private val undoStack = ArrayDeque<EditorSnapshot>()
  private val redoStack = ArrayDeque<EditorSnapshot>()

  val canUndo: Boolean get() = undoStack.size > 1
  val canRedo: Boolean get() = redoStack.isNotEmpty()

  fun reset(initial: EditorSnapshot) {
    undoStack.clear()
    redoStack.clear()
    undoStack.addLast(initial)
  }

  fun record(snapshot: EditorSnapshot) {
    if (undoStack.lastOrNull() == snapshot) return
    undoStack.addLast(snapshot)
    if (undoStack.size > maxHistory) {
      undoStack.removeFirst()
    }
    redoStack.clear()
  }

  fun undo(): EditorSnapshot? {
    if (!canUndo) return null
    val current = undoStack.removeLast()
    redoStack.addLast(current)
    return undoStack.lastOrNull()
  }

  fun redo(): EditorSnapshot? {
    if (!canRedo) return null
    val restored = redoStack.removeLast()
    undoStack.addLast(restored)
    return restored
  }
}

enum class RichFormatAction {
  BOLD,
  ITALIC,
  UNDERLINE,
  STRIKETHROUGH,
  H1,
  H2,
  H3,
  BULLET_LIST,
  NUMBERED_LIST,
  QUOTE,
  CODE_BLOCK,
}

object RichTextFormatter {

  fun applyFormat(
    text: String,
    selectionStart: Int,
    selectionEnd: Int,
    action: RichFormatAction,
  ): Pair<String, IntRange> {
    val start = selectionStart.coerceIn(0, text.length)
    val end = selectionEnd.coerceIn(start, text.length)

    return when (action) {
      RichFormatAction.BOLD -> wrapSelection(text, start, end, "**", "**", "bold")
      RichFormatAction.ITALIC -> wrapSelection(text, start, end, "*", "*", "italic")
      RichFormatAction.UNDERLINE -> wrapSelection(text, start, end, "<u>", "</u>", "underline")
      RichFormatAction.STRIKETHROUGH -> wrapSelection(text, start, end, "~~", "~~", "strikethrough")
      RichFormatAction.H1 -> prefixCurrentLine(text, start, "# ")
      RichFormatAction.H2 -> prefixCurrentLine(text, start, "## ")
      RichFormatAction.H3 -> prefixCurrentLine(text, start, "### ")
      RichFormatAction.BULLET_LIST -> prefixCurrentLine(text, start, "- ")
      RichFormatAction.NUMBERED_LIST -> prefixCurrentLine(text, start, "1. ")
      RichFormatAction.QUOTE -> prefixCurrentLine(text, start, "> ")
      RichFormatAction.CODE_BLOCK -> wrapSelection(text, start, end, "\n```\n", "\n```\n", "code")
    }
  }

  private fun wrapSelection(
    text: String,
    start: Int,
    end: Int,
    prefix: String,
    suffix: String,
    placeholder: String,
  ): Pair<String, IntRange> {
    val selected = text.substring(start, end)
    val body = selected.ifEmpty { placeholder }
    val newText = buildString {
      append(text.substring(0, start))
      append(prefix)
      append(body)
      append(suffix)
      append(text.substring(end))
    }
    val cursorStart = start + prefix.length
    val cursorEnd = cursorStart + body.length
    return newText to (cursorStart..cursorEnd)
  }

  private fun prefixCurrentLine(
    text: String,
    cursorPos: Int,
    prefix: String,
  ): Pair<String, IntRange> {
    val lineStart = text.lastIndexOf('\n', (cursorPos - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val newText = buildString {
      append(text.substring(0, lineStart))
      append(prefix)
      append(text.substring(lineStart))
    }
    val newPos = cursorPos + prefix.length
    return newText to (newPos..newPos)
  }

  /**
   * Renders Markdown-formatted note text (headings, bold, italic, underline, strikethrough,
   * quotes, lists, code blocks) into a styled Compose AnnotatedString.
   */
  fun renderRichPreview(
    markdown: String,
    accentColor: Color,
    codeBgColor: Color,
    baseFontSizeSp: Float = 16f,
  ): AnnotatedString = buildAnnotatedString {
    val lines = markdown.split("\n")
    var inCodeBlock = false
    lines.forEachIndexed { index, rawLine ->
      val line = rawLine
      if (line.trim().startsWith("```")) {
        inCodeBlock = !inCodeBlock
        if (index < lines.lastIndex) append("\n")
        return@forEachIndexed
      }

      if (inCodeBlock) {
        withStyle(
          SpanStyle(
            fontFamily = FontFamily.Monospace,
            background = codeBgColor,
            fontSize = (baseFontSizeSp - 1f).sp,
          )
        ) {
          append(line)
        }
      } else {
        when {
          line.startsWith("### ") -> {
            withStyle(
              SpanStyle(fontWeight = FontWeight.Bold, fontSize = (baseFontSizeSp + 2f).sp)
            ) {
              appendInlineMarkdown(line.removePrefix("### "), codeBgColor)
            }
          }
          line.startsWith("## ") -> {
            withStyle(
              SpanStyle(fontWeight = FontWeight.Bold, fontSize = (baseFontSizeSp + 4f).sp)
            ) {
              appendInlineMarkdown(line.removePrefix("## "), codeBgColor)
            }
          }
          line.startsWith("# ") -> {
            withStyle(
              SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = (baseFontSizeSp + 7f).sp)
            ) {
              appendInlineMarkdown(line.removePrefix("# "), codeBgColor)
            }
          }
          line.startsWith("> ") -> {
            withStyle(
              SpanStyle(
                fontStyle = FontStyle.Italic,
                color = accentColor,
              )
            ) {
              append("❝ ")
              appendInlineMarkdown(line.removePrefix("> "), codeBgColor)
            }
          }
          line.startsWith("- ") || line.startsWith("* ") -> {
            append("• ")
            appendInlineMarkdown(line.drop(2), codeBgColor)
          }
          else -> {
            appendInlineMarkdown(line, codeBgColor)
          }
        }
      }
      if (index < lines.lastIndex) append("\n")
    }
  }

  private fun AnnotatedString.Builder.appendInlineMarkdown(line: String, codeBg: Color) {
    var i = 0
    while (i < line.length) {
      when {
        line.startsWith("**", i) -> {
          val close = line.indexOf("**", i + 2)
          if (close != -1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
              append(line.substring(i + 2, close))
            }
            i = close + 2
          } else {
            append(line[i++])
          }
        }
        line.startsWith("~~", i) -> {
          val close = line.indexOf("~~", i + 2)
          if (close != -1) {
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
              append(line.substring(i + 2, close))
            }
            i = close + 2
          } else {
            append(line[i++])
          }
        }
        line.startsWith("<u>", i) -> {
          val close = line.indexOf("</u>", i + 3)
          if (close != -1) {
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
              append(line.substring(i + 3, close))
            }
            i = close + 4
          } else {
            append(line[i++])
          }
        }
        line.startsWith("`", i) -> {
          val close = line.indexOf("`", i + 1)
          if (close != -1) {
            withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
              append(line.substring(i + 1, close))
            }
            i = close + 1
          } else {
            append(line[i++])
          }
        }
        line.startsWith("*", i) -> {
          val close = line.indexOf("*", i + 1)
          if (close != -1) {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
              append(line.substring(i + 1, close))
            }
            i = close + 1
          } else {
            append(line[i++])
          }
        }
        else -> append(line[i++])
      }
    }
  }
}
