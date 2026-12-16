package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.local.ChecklistItem
import com.example.data.local.NoteWithDetails
import com.example.security.InputSanitizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class ExportFormat(val extension: String, val mimeType: String) {
  PDF("pdf", "application/pdf"),
  TXT("txt", "text/plain"),
  MARKDOWN("md", "text/markdown"),
  DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
  PNG("png", "image/png"),
}

/**
 * Exports notes to PDF (multi-page, RTL-compatible via StaticLayout), TXT, Markdown,
 * valid OOXML DOCX, and shareable PNG image cards.
 */
@Singleton
class DocumentExporter @Inject constructor(
  @param:ApplicationContext private val context: Context,
) {
  private val exportDir: File
    get() = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

  suspend fun exportNoteToUri(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    format: ExportFormat,
    destinationUri: Uri,
    customTypeface: Typeface? = null,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          writeNoteToStream(note, checklist, format, out, customTypeface)
        } ?: error("Cannot open output stream")
      }
    }

  suspend fun exportNoteToShareUri(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    format: ExportFormat,
    customTypeface: Typeface? = null,
  ): Result<Uri> =
    withContext(Dispatchers.IO) {
      runCatching {
        val baseName = InputSanitizer.sanitizeFileName(note.note.title, "note")
        val file = File(exportDir, "${baseName}_${System.currentTimeMillis()}.${format.extension}")
        file.outputStream().use { out ->
          writeNoteToStream(note, checklist, format, out, customTypeface)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      }
    }

  private fun writeNoteToStream(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    format: ExportFormat,
    out: OutputStream,
    customTypeface: Typeface?,
  ) {
    when (format) {
      ExportFormat.TXT -> out.write(buildPlainText(note, checklist).toByteArray(Charsets.UTF_8))
      ExportFormat.MARKDOWN -> out.write(buildMarkdown(note, checklist).toByteArray(Charsets.UTF_8))
      ExportFormat.PDF -> writePdf(note, checklist, out, customTypeface)
      ExportFormat.DOCX -> writeDocx(note, checklist, out)
      ExportFormat.PNG -> writeShareImagePng(note, checklist, out, customTypeface)
    }
  }

  fun buildPlainText(note: NoteWithDetails, checklist: List<ChecklistItem>): String {
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.note.updatedAt))
    return buildString {
      appendLine(note.note.title.ifBlank { "Untitled Note" })
      appendLine("Updated: $dateStr")
      note.notebook?.let { appendLine("Notebook: ${it.name}") }
      if (note.tags.isNotEmpty()) {
        appendLine("Tags: ${note.tags.joinToString(", ") { "#${it.name}" }}")
      }
      appendLine("----------------------------------------")
      appendLine()
      appendLine(note.note.contentMarkdown)
      if (checklist.isNotEmpty()) {
        appendLine()
        appendLine("Checklist:")
        checklist.forEach { item ->
          appendLine("${if (item.isChecked) "[x]" else "[ ]"} ${item.text}")
        }
      }
    }
  }

  fun buildMarkdown(note: NoteWithDetails, checklist: List<ChecklistItem>): String {
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(note.note.updatedAt))
    return buildString {
      appendLine("# ${note.note.title.ifBlank { "Untitled Note" }}")
      appendLine()
      appendLine("_Updated: ${dateStr}_")
      note.notebook?.let { appendLine("_Notebook: ${it.name}_") }
      if (note.tags.isNotEmpty()) {
        appendLine("_Tags: ${note.tags.joinToString(" ") { "#${it.name}" }}_")
      }
      appendLine()
      appendLine(note.note.contentMarkdown)
      if (checklist.isNotEmpty()) {
        appendLine()
        appendLine("## Checklist")
        checklist.forEach { item ->
          appendLine("- ${if (item.isChecked) "[x]" else "[ ]"} ${item.text}")
        }
      }
    }
  }

  private fun writePdf(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    out: OutputStream,
    customTypeface: Typeface?,
  ) {
    val pageWidth = 595 // A4 points at 72 dpi
    val pageHeight = 842
    val margin = 44
    val contentWidth = pageWidth - margin * 2

    val document = PdfDocument()
    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B263B")
        textSize = 20f
        typeface = Typeface.create(customTypeface ?: Typeface.DEFAULT, Typeface.BOLD)
      }
    val metaPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5C6B73")
        textSize = 10f
        typeface = customTypeface ?: Typeface.DEFAULT
      }
    val bodyPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#222222")
        textSize = 12f
        typeface = customTypeface ?: Typeface.DEFAULT
      }

    val titleText = note.note.title.ifBlank { "Untitled Note" }
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.note.updatedAt))
    val metaText =
      buildString {
        append("Updated: $dateStr")
        note.notebook?.let { append("  •  ${it.name}") }
        if (note.tags.isNotEmpty()) append("  •  ${note.tags.joinToString(", ") { "#${it.name}" }}")
      }
    val bodyText =
      buildString {
        append(note.note.contentMarkdown)
        if (checklist.isNotEmpty()) {
          append("\n\nChecklist:\n")
          checklist.forEach { item ->
            append("${if (item.isChecked) "☑" else "☐"} ${item.text}\n")
          }
        }
      }

    val titleLayout =
      StaticLayout.Builder.obtain(titleText, 0, titleText.length, titlePaint, contentWidth)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .build()
    val metaLayout =
      StaticLayout.Builder.obtain(metaText, 0, metaText.length, metaPaint, contentWidth).build()
    val bodyLayout =
      StaticLayout.Builder.obtain(bodyText, 0, bodyText.length, bodyPaint, contentWidth)
        .setLineSpacing(4f, 1.25f)
        .build()

    var pageNumber = 1
    var bodyLineIndex = 0
    val totalLines = bodyLayout.lineCount

    while (pageNumber == 1 || bodyLineIndex < totalLines) {
      val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
      val page = document.startPage(pageInfo)
      val canvas = page.canvas
      var cursorY = margin.toFloat()

      if (pageNumber == 1) {
        canvas.save()
        canvas.translate(margin.toFloat(), cursorY)
        titleLayout.draw(canvas)
        canvas.restore()
        cursorY += titleLayout.height + 8f

        canvas.save()
        canvas.translate(margin.toFloat(), cursorY)
        metaLayout.draw(canvas)
        canvas.restore()
        cursorY += metaLayout.height + 16f
      }

      val maxY = (pageHeight - margin).toFloat()
      val startLine = bodyLineIndex
      val startTop = if (startLine < totalLines) bodyLayout.getLineTop(startLine) else 0

      while (bodyLineIndex < totalLines) {
        val lineBottom = bodyLayout.getLineBottom(bodyLineIndex) - startTop
        if (cursorY + lineBottom > maxY && bodyLineIndex > startLine) break
        bodyLineIndex++
      }

      if (bodyLineIndex > startLine) {
        val sliceHeight = bodyLayout.getLineBottom(bodyLineIndex - 1) - startTop
        canvas.save()
        canvas.translate(margin.toFloat(), cursorY - startTop)
        canvas.clipRect(0, startTop, contentWidth, startTop + sliceHeight)
        bodyLayout.draw(canvas)
        canvas.restore()
      }

      document.finishPage(page)
      pageNumber++
      if (totalLines == 0) break
    }

    document.writeTo(out)
    document.close()
  }

  private fun writeDocx(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    out: OutputStream,
  ) {
    val titleEsc = xmlEscape(note.note.title.ifBlank { "Untitled Note" })
    val paragraphs = buildString {
      append("<w:p><w:pPr><w:pStyle w:val=\"Title\"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val=\"36\"/></w:rPr><w:t>$titleEsc</w:t></w:r></w:p>")
      note.note.contentMarkdown.split("\n").forEach { rawLine ->
        val trimmed = rawLine.trimStart()
        when {
          trimmed.startsWith("# ") -> {
            val t = xmlEscape(trimmed.removePrefix("# "))
            append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"30\"/></w:rPr><w:t>$t</w:t></w:r></w:p>")
          }
          trimmed.startsWith("## ") -> {
            val t = xmlEscape(trimmed.removePrefix("## "))
            append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"26\"/></w:rPr><w:t>$t</w:t></w:r></w:p>")
          }
          trimmed.startsWith("### ") -> {
            val t = xmlEscape(trimmed.removePrefix("### "))
            append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"24\"/></w:rPr><w:t>$t</w:t></w:r></w:p>")
          }
          else -> {
            val t = xmlEscape(rawLine)
            append("<w:p><w:r><w:t xml:space=\"preserve\">$t</w:t></w:r></w:p>")
          }
        }
      }
      if (checklist.isNotEmpty()) {
        append("<w:p><w:r><w:rPr><w:b/></w:rPr><w:t>Checklist</w:t></w:r></w:p>")
        checklist.forEach { item ->
          val mark = if (item.isChecked) "☑" else "☐"
          append("<w:p><w:r><w:t xml:space=\"preserve\">${xmlEscape("$mark ${item.text}")}</w:t></w:r></w:p>")
        }
      }
    }

    val contentTypes =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

    val rels =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    val documentXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $paragraphs
    <w:sectPr/>
  </w:body>
</w:document>"""

    ZipOutputStream(out).use { zip ->
      zip.putNextEntry(ZipEntry("[Content_Types].xml"))
      zip.write(contentTypes.toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      zip.putNextEntry(ZipEntry("_rels/.rels"))
      zip.write(rels.toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      zip.putNextEntry(ZipEntry("word/document.xml"))
      zip.write(documentXml.toByteArray(Charsets.UTF_8))
      zip.closeEntry()
    }
  }

  private fun writeShareImagePng(
    note: NoteWithDetails,
    checklist: List<ChecklistItem>,
    out: OutputStream,
    customTypeface: Typeface?,
  ) {
    val width = 1080
    val padding = 72
    val innerWidth = width - padding * 2

    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B263B")
        textSize = 48f
        typeface = Typeface.create(customTypeface ?: Typeface.DEFAULT, Typeface.BOLD)
      }
    val bodyPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B2D42")
        textSize = 32f
        typeface = customTypeface ?: Typeface.DEFAULT
      }
    val footerPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2A9D8F")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }

    val title = note.note.title.ifBlank { "Untitled Note" }
    val body =
      buildString {
        append(note.note.contentMarkdown.take(1800))
        if (checklist.isNotEmpty()) {
          append("\n\n")
          checklist.take(10).forEach {
            append("${if (it.isChecked) "☑" else "☐"} ${it.text}\n")
          }
        }
      }

    val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, innerWidth).build()
    val bodyLayout =
      StaticLayout.Builder.obtain(body, 0, body.length, bodyPaint, innerWidth)
        .setLineSpacing(8f, 1.3f)
        .build()

    val height = (padding * 2 + titleLayout.height + 36 + bodyLayout.height + 84).coerceIn(600, 3200)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.parseColor("#FAF8F5"))

    // Top accent bar
    val accentPaint = Paint().apply { color = Color.parseColor("#1B263B") }
    canvas.drawRect(0f, 0f, width.toFloat(), 18f, accentPaint)

    canvas.save()
    canvas.translate(padding.toFloat(), padding.toFloat())
    titleLayout.draw(canvas)
    canvas.translate(0f, titleLayout.height + 32f)
    bodyLayout.draw(canvas)
    canvas.restore()

    canvas.drawText("InkVault", padding.toFloat(), (height - 36).toFloat(), footerPaint)
    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    bitmap.recycle()
  }

  private fun xmlEscape(text: String): String =
    text
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
