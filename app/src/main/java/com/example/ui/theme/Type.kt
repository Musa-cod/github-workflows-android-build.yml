package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.AppFontChoice

val PlusJakartaSansFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val PlayfairDisplayFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val LoraFontFamily = FontFamily(Font(R.font.lora, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val NotoNaskhArabicFamily = FontFamily(Font(R.font.noto_naskh_arabic, FontWeight.Normal))
val NotoNastaliqUrduFamily = FontFamily(Font(R.font.noto_nastaliq_urdu, FontWeight.Normal))

fun AppFontChoice.toComposeFontFamily(): FontFamily =
  when (this) {
    AppFontChoice.PLUS_JAKARTA_SANS -> PlusJakartaSansFamily
    AppFontChoice.INTER -> InterFontFamily
    AppFontChoice.PLAYFAIR_DISPLAY -> PlayfairDisplayFamily
    AppFontChoice.LORA -> LoraFontFamily
    AppFontChoice.JETBRAINS_MONO -> JetBrainsMonoFamily
    AppFontChoice.NOTO_NASKH_ARABIC -> NotoNaskhArabicFamily
    AppFontChoice.NOTO_NASTALIQ_URDU -> NotoNastaliqUrduFamily
    AppFontChoice.SYSTEM -> FontFamily.Default
  }

fun AppFontChoice.toFontResId(): Int? =
  when (this) {
    AppFontChoice.PLUS_JAKARTA_SANS -> R.font.plus_jakarta_sans
    AppFontChoice.INTER -> R.font.inter
    AppFontChoice.PLAYFAIR_DISPLAY -> R.font.playfair_display
    AppFontChoice.LORA -> R.font.lora
    AppFontChoice.JETBRAINS_MONO -> R.font.jetbrains_mono
    AppFontChoice.NOTO_NASKH_ARABIC -> R.font.noto_naskh_arabic
    AppFontChoice.NOTO_NASTALIQ_URDU -> R.font.noto_nastaliq_urdu
    AppFontChoice.SYSTEM -> null
  }

fun buildInkVaultTypography(
  fontChoice: AppFontChoice,
  bodySizeSp: Float,
  lineSpacingMultiplier: Float,
): Typography {
  val bodyFamily = fontChoice.toComposeFontFamily()
  val displayFamily =
    if (fontChoice == AppFontChoice.NOTO_NASTALIQ_URDU || fontChoice == AppFontChoice.NOTO_NASKH_ARABIC) {
      bodyFamily
    } else {
      PlayfairDisplayFamily
    }
  val bodyLineHeight = (bodySizeSp * lineSpacingMultiplier).sp

  return Typography(
    displaySmall =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = bodySizeSp.sp,
        lineHeight = bodyLineHeight,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (bodySizeSp - 2f).coerceAtLeast(12f).sp,
        lineHeight = ((bodySizeSp - 2f).coerceAtLeast(12f) * lineSpacingMultiplier).sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = bodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
      ),
  )
}
