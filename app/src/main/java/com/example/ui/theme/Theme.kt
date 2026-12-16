package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppFontChoice
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.localization.SupportedLanguages

val InkVaultShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
  )

@Composable
fun InkVaultTheme(
  preferences: UserPreferences = UserPreferences(),
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val isDark =
    when (preferences.themeMode) {
      ThemeMode.SYSTEM -> systemDark
      ThemeMode.LIGHT -> false
      ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
  val isAmoled = preferences.themeMode == ThemeMode.AMOLED

  val baseColorScheme =
    when {
      preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val ctx = LocalContext.current
        val dynamic = if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        if (isAmoled) {
          dynamic.copy(background = AmoledBlack, surface = AmoledBlack)
        } else {
          dynamic
        }
      }
      else ->
        buildInkVaultColorScheme(
          colorTheme = preferences.colorTheme,
          customColorArgb = preferences.customColorArgb,
          darkTheme = isDark,
          amoledBlack = isAmoled,
        )
    }

  val effectiveFont =
    if (preferences.fontChoice == AppFontChoice.PLUS_JAKARTA_SANS) {
      SupportedLanguages.recommendedFontForLanguage(preferences.languageTag)
        ?: preferences.fontChoice
    } else {
      preferences.fontChoice
    }

  val typography =
    buildInkVaultTypography(
      fontChoice = effectiveFont,
      bodySizeSp = preferences.fontSizeSp,
      lineSpacingMultiplier = preferences.lineSpacingMultiplier,
    )

  val layoutDirection =
    if (SupportedLanguages.isRtl(preferences.languageTag)) LayoutDirection.Rtl
    else LayoutDirection.Ltr

  CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
    MaterialTheme(
      colorScheme = baseColorScheme,
      typography = typography,
      shapes = InkVaultShapes,
      content = content,
    )
  }
}
