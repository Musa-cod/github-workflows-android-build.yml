package com.example.security

import java.io.File

/**
 * Validates and sanitizes all user-supplied and externally imported strings/filenames
 * to prevent path traversal, control-character injection, and oversized payloads.
 */
object InputSanitizer {
  private const val MAX_TITLE_LENGTH = 200
  private const val MAX_NOTEBOOK_LENGTH = 80
  private const val MAX_TAG_LENGTH = 40
  private const val MAX_FILENAME_LENGTH = 120
  private const val MAX_IMPORT_CHARS = 500_000

  private val controlCharsRegex = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")
  private val unsafeFilenameRegex = Regex("[^A-Za-z0-9._\\- ]")

  fun sanitizeTitle(raw: String): String {
    return raw
      .replace(controlCharsRegex, "")
      .replace("\r\n", " ")
      .replace('\n', ' ')
      .trim()
      .take(MAX_TITLE_LENGTH)
  }

  fun sanitizeNotebookName(raw: String): String {
    return raw
      .replace(controlCharsRegex, "")
      .replace("\r", "")
      .replace("\n", " ")
      .trim()
      .take(MAX_NOTEBOOK_LENGTH)
  }

  fun sanitizeTag(raw: String): String {
    return raw
      .replace("#", "")
      .replace(controlCharsRegex, "")
      .replace("\r", "")
      .replace("\n", "")
      .trim()
      .take(MAX_TAG_LENGTH)
  }

  fun sanitizeContent(raw: String): String {
    return raw
      .replace(controlCharsRegex, "")
      .replace("\r\n", "\n")
      .take(MAX_IMPORT_CHARS)
  }

  fun sanitizeFileName(raw: String, fallback: String = "attachment"): String {
    val base =
      raw
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace("..", "_")
        .replace(controlCharsRegex, "")
        .replace(unsafeFilenameRegex, "_")
        .trim()
        .trimStart('.')
        .take(MAX_FILENAME_LENGTH)
    return base.ifBlank { fallback }
  }

  /**
   * Ensures a resolved file path remains strictly inside [baseDir] to block path traversal.
   */
  fun resolveConfinedFile(baseDir: File, relativeName: String): File {
    val safeName = sanitizeFileName(relativeName)
    val baseCanonical = baseDir.canonicalFile
    val candidate = File(baseCanonical, safeName).canonicalFile
    val basePathWithSep =
      if (baseCanonical.path.endsWith(File.separator)) baseCanonical.path
      else baseCanonical.path + File.separator
    require(candidate.path.startsWith(basePathWithSep)) {
      "Resolved path escapes confined directory"
    }
    return candidate
  }

  fun isValidGeminiApiKey(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.length in 20..200 && !trimmed.any { it.isWhitespace() }
  }

  fun sanitizeSearchQuery(raw: String): String {
    return raw
      .replace(controlCharsRegex, "")
      .replace("\"", "")
      .replace("*", "")
      .trim()
      .take(120)
  }
}
