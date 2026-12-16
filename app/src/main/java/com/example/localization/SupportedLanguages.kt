package com.example.localization

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.data.preferences.AppFontChoice

data class LanguageOption(
  val tag: String,
  val englishName: String,
  val nativeName: String,
  val isRtl: Boolean = false,
)

object SupportedLanguages {
  private val rtlTags = setOf("ur", "ar", "fa", "he", "iw", "ps", "sd", "ug", "yi")

  val all: List<LanguageOption> = listOf(
    LanguageOption("en", "English", "English"),
    LanguageOption("ur", "Urdu", "اردو", isRtl = true),
    LanguageOption("ur-Latn", "Roman Urdu", "Roman Urdu", isRtl = false),
    LanguageOption("ar", "Arabic", "العربية", isRtl = true),
    LanguageOption("fa", "Persian", "فارسی", isRtl = true),
    LanguageOption("he", "Hebrew", "עברית", isRtl = true),
    LanguageOption("ps", "Pashto", "پښتو", isRtl = true),
    LanguageOption("sd", "Sindhi", "سنڌي", isRtl = true),
    LanguageOption("ug", "Uyghur", "ئۇيغۇرچە", isRtl = true),
    LanguageOption("yi", "Yiddish", "ייִדיש", isRtl = true),
    LanguageOption("hi", "Hindi", "हिन्दी"),
    LanguageOption("bn", "Bengali", "বাংলা"),
    LanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ"),
    LanguageOption("gu", "Gujarati", "ગુજરાતી"),
    LanguageOption("mr", "Marathi", "मराठी"),
    LanguageOption("ta", "Tamil", "தமிழ்"),
    LanguageOption("te", "Telugu", "తెలుగు"),
    LanguageOption("kn", "Kannada", "ಕನ್ನಡ"),
    LanguageOption("ml", "Malayalam", "മലയാളം"),
    LanguageOption("or", "Odia", "ଓଡ଼ିଆ"),
    LanguageOption("si", "Sinhala", "සිංහල"),
    LanguageOption("ne", "Nepali", "नेपाली"),
    LanguageOption("es", "Spanish", "Español"),
    LanguageOption("fr", "French", "Français"),
    LanguageOption("de", "German", "Deutsch"),
    LanguageOption("it", "Italian", "Italiano"),
    LanguageOption("pt", "Portuguese", "Português"),
    LanguageOption("ru", "Russian", "Русский"),
    LanguageOption("uk", "Ukrainian", "Українська"),
    LanguageOption("pl", "Polish", "Polski"),
    LanguageOption("nl", "Dutch", "Nederlands"),
    LanguageOption("cs", "Czech", "Čeština"),
    LanguageOption("sk", "Slovak", "Slovenčina"),
    LanguageOption("ro", "Romanian", "Română"),
    LanguageOption("hu", "Hungarian", "Magyar"),
    LanguageOption("bg", "Bulgarian", "Български"),
    LanguageOption("el", "Greek", "Ελληνικά"),
    LanguageOption("tr", "Turkish", "Türkçe"),
    LanguageOption("az", "Azerbaijani", "Azərbaycan"),
    LanguageOption("kk", "Kazakh", "Қазақ"),
    LanguageOption("uz", "Uzbek", "Oʻzbek"),
    LanguageOption("ky", "Kyrgyz", "Кыргызча"),
    LanguageOption("tg", "Tajik", "Тоҷикӣ"),
    LanguageOption("tk", "Turkmen", "Türkmençe"),
    LanguageOption("zh-CN", "Chinese (Simplified)", "简体中文"),
    LanguageOption("zh-TW", "Chinese (Traditional)", "繁體中文"),
    LanguageOption("ja", "Japanese", "日本語"),
    LanguageOption("ko", "Korean", "한국어"),
    LanguageOption("vi", "Vietnamese", "Tiếng Việt"),
    LanguageOption("th", "Thai", "ไทย"),
    LanguageOption("id", "Indonesian", "Bahasa Indonesia"),
    LanguageOption("ms", "Malay", "Bahasa Melayu"),
    LanguageOption("tl", "Filipino", "Filipino"),
    LanguageOption("km", "Khmer", "ខ្មែរ"),
    LanguageOption("lo", "Lao", "ລາວ"),
    LanguageOption("my", "Burmese", "မြန်မာ"),
    LanguageOption("mn", "Mongolian", "Монгол"),
    LanguageOption("ka", "Georgian", "ქართული"),
    LanguageOption("hy", "Armenian", "Հայերեն"),
    LanguageOption("sq", "Albanian", "Shqip"),
    LanguageOption("sr", "Serbian", "Српски"),
    LanguageOption("hr", "Croatian", "Hrvatski"),
    LanguageOption("bs", "Bosnian", "Bosanski"),
    LanguageOption("sl", "Slovenian", "Slovenščina"),
    LanguageOption("mk", "Macedonian", "Македонски"),
    LanguageOption("et", "Estonian", "Eesti"),
    LanguageOption("lv", "Latvian", "Latviešu"),
    LanguageOption("lt", "Lithuanian", "Lietuvių"),
    LanguageOption("fi", "Finnish", "Suomi"),
    LanguageOption("sv", "Swedish", "Svenska"),
    LanguageOption("da", "Danish", "Dansk"),
    LanguageOption("nb", "Norwegian", "Norsk"),
    LanguageOption("is", "Icelandic", "Íslenska"),
    LanguageOption("ga", "Irish", "Gaeilge"),
    LanguageOption("cy", "Welsh", "Cymraeg"),
    LanguageOption("eu", "Basque", "Euskara"),
    LanguageOption("ca", "Catalan", "Català"),
    LanguageOption("gl", "Galician", "Galego"),
    LanguageOption("mt", "Maltese", "Malti"),
    LanguageOption("lb", "Luxembourgish", "Lëtzebuergesch"),
    LanguageOption("be", "Belarusian", "Беларуская"),
    LanguageOption("sw", "Swahili", "Kiswahili"),
    LanguageOption("am", "Amharic", "አማርኛ"),
    LanguageOption("ha", "Hausa", "Hausa"),
    LanguageOption("yo", "Yoruba", "Yorùbá"),
    LanguageOption("ig", "Igbo", "Igbo"),
    LanguageOption("zu", "Zulu", "isiZulu"),
    LanguageOption("xh", "Xhosa", "isiXhosa"),
    LanguageOption("af", "Afrikaans", "Afrikaans"),
    LanguageOption("so", "Somali", "Soomaali"),
    LanguageOption("rw", "Kinyarwanda", "Kinyarwanda"),
    LanguageOption("mg", "Malagasy", "Malagasy"),
    LanguageOption("ht", "Haitian Creole", "Kreyòl Ayisyen"),
    LanguageOption("jv", "Javanese", "Basa Jawa"),
    LanguageOption("su", "Sundanese", "Basa Sunda"),
    LanguageOption("mi", "Māori", "Te Reo Māori"),
    LanguageOption("eo", "Esperanto", "Esperanto"),
  )

  fun isRtl(tag: String): Boolean {
    if (tag.equals("ur-Latn", ignoreCase = true)) return false
    val base = tag.substringBefore('-').lowercase()
    return base in rtlTags
  }

  fun recommendedFontForLanguage(tag: String): AppFontChoice? {
    val base = tag.substringBefore('-').lowercase()
    return when {
      tag.equals("ur-Latn", ignoreCase = true) -> null
      base == "ur" -> AppFontChoice.NOTO_NASTALIQ_URDU
      base in setOf("ar", "fa", "ps", "sd", "ug") -> AppFontChoice.NOTO_NASKH_ARABIC
      else -> null
    }
  }
}

object AppLocaleManager {
  fun applyLanguage(tag: String) {
    val locales = LocaleListCompat.forLanguageTags(tag)
    AppCompatDelegate.setApplicationLocales(locales)
  }
}
