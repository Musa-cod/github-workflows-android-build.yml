package com.example.data.preferences

import androidx.compose.ui.graphics.Color

enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
  AMOLED,
}

enum class AppColorTheme(
  val displayName: String,
  val primaryColor: Color,
  val secondaryColor: Color,
  val tertiaryColor: Color,
) {
  MIDNIGHT_INK("Midnight Ink", Color(0xFF1B263B), Color(0xFF2A9D8F), Color(0xFFE0A458)),
  FOREST_SAGE("Forest Sage", Color(0xFF2D6A4F), Color(0xFF52B788), Color(0xFFD4A373)),
  WARM_AMBER("Warm Amber", Color(0xFFB5651D), Color(0xFFE09F3E), Color(0xFF335C67)),
  CRIMSON_QUILL("Crimson Quill", Color(0xFF9B2226), Color(0xFFCA6702), Color(0xFF005F73)),
  OCEAN_SLATE("Ocean Slate", Color(0xFF005F73), Color(0xFF0A9396), Color(0xFFEE9B00)),
  LAVENDER_DUSK("Lavender Dusk", Color(0xFF5A4E7C), Color(0xFF8C7AE6), Color(0xFFE17055)),
  TERRACOTTA("Terracotta Clay", Color(0xFFBC4749), Color(0xFF6A994E), Color(0xFFF2CC8F)),
  EMERALD_VAULT("Emerald Vault", Color(0xFF006D77), Color(0xFF83C5BE), Color(0xFFE29578)),
  NORDIC_ICE("Nordic Ice", Color(0xFF2E5A88), Color(0xFF5E81AC), Color(0xFF88C0D0)),
  ROSE_QUARTZ("Rose Quartz", Color(0xFFA44A63), Color(0xFFD88C9A), Color(0xFF5C80BC)),
  OBSIDIAN_GOLD("Obsidian Gold", Color(0xFF3A302C), Color(0xFFC59B27), Color(0xFF5C6B73)),
  CYBER_TEAL("Cyber Teal", Color(0xFF007F8C), Color(0xFF00B4D8), Color(0xFFF77F00)),
  CUSTOM("Custom Color", Color(0xFF1B263B), Color(0xFF2A9D8F), Color(0xFFE0A458)),
}

enum class AppFontChoice(val displayName: String) {
  PLUS_JAKARTA_SANS("Plus Jakarta Sans"),
  INTER("Inter"),
  PLAYFAIR_DISPLAY("Playfair Display"),
  LORA("Lora"),
  JETBRAINS_MONO("JetBrains Mono"),
  NOTO_NASKH_ARABIC("Noto Naskh Arabic"),
  NOTO_NASTALIQ_URDU("Noto Nastaliq Urdu"),
  SYSTEM("System Default"),
}

enum class WritingStyle(val displayName: String, val promptInstruction: String) {
  FORMAL("Formal", "Use formal, polished, and structured language."),
  CASUAL("Casual", "Use relaxed, conversational, everyday language."),
  PROFESSIONAL("Professional", "Use clear, executive, business-professional language."),
  CREATIVE("Creative", "Use vivid, expressive, imaginative literary language."),
  ACADEMIC("Academic", "Use rigorous, analytical, scholarly tone and precision."),
  FRIENDLY("Friendly", "Use warm, encouraging, approachable language."),
  PERSUASIVE("Persuasive", "Use compelling, clear, action-oriented rhetoric."),
  CONCISE("Concise", "Be ultra-brief, direct, and high-signal without filler."),
}

enum class BackupFrequency(val displayName: String, val intervalDays: Long) {
  OFF("Off", 0L),
  DAILY("Daily", 1L),
  WEEKLY("Weekly", 7L),
  MONTHLY("Monthly", 30L),
}

enum class NoteSortOrder {
  UPDATED_DESC,
  CREATED_DESC,
  TITLE_ASC,
  CUSTOM,
}

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val colorTheme: AppColorTheme = AppColorTheme.MIDNIGHT_INK,
  val customColorArgb: Int = 0xFF1B263B.toInt(),
  val useDynamicColor: Boolean = false,
  val fontChoice: AppFontChoice = AppFontChoice.PLUS_JAKARTA_SANS,
  val fontSizeSp: Float = 16f,
  val lineSpacingMultiplier: Float = 1.4f,
  val appLockEnabled: Boolean = false,
  val biometricEnabled: Boolean = false,
  val autoLockSeconds: Int = 60,
  val screenshotProtectionEnabled: Boolean = false,
  val hasAppLockPin: Boolean = false,
  val hasGeminiApiKey: Boolean = false,
  val writingStyle: WritingStyle = WritingStyle.PROFESSIONAL,
  val languageTag: String = "en",
  val backupFrequency: BackupFrequency = BackupFrequency.OFF,
  val maxKeptBackups: Int = 5,
  val lastBackupTimestamp: Long = 0L,
  val driveBackupFolderUri: String? = null,
  val noteSortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
  val onboardingCompleted: Boolean = false,
)
