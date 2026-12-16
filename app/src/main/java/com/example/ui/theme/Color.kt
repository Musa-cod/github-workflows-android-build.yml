package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.data.preferences.AppColorTheme

val PaperCream = Color(0xFFFAF8F5)
val PaperSurfaceVariant = Color(0xFFF0ECE4)
val InkCharcoal = Color(0xFF191C20)
val DarkSurface = Color(0xFF121418)
val DarkSurfaceContainer = Color(0xFF1C2026)
val AmoledBlack = Color(0xFF000000)
val AmoledSurfaceContainer = Color(0xFF0D0F12)

fun buildInkVaultColorScheme(
  colorTheme: AppColorTheme,
  customColorArgb: Int,
  darkTheme: Boolean,
  amoledBlack: Boolean,
): ColorScheme {
  val primary =
    if (colorTheme == AppColorTheme.CUSTOM) Color(customColorArgb) else colorTheme.primaryColor
  val secondary =
    if (colorTheme == AppColorTheme.CUSTOM) shiftHue(primary, 38f) else colorTheme.secondaryColor
  val tertiary =
    if (colorTheme == AppColorTheme.CUSTOM) shiftHue(primary, -45f) else colorTheme.tertiaryColor

  return if (darkTheme) {
    val bg = if (amoledBlack) AmoledBlack else DarkSurface
    val surfaceContainer = if (amoledBlack) AmoledSurfaceContainer else DarkSurfaceContainer
    val brightPrimary = lighten(primary, 0.42f)
    val brightSecondary = lighten(secondary, 0.32f)
    val brightTertiary = lighten(tertiary, 0.25f)
    darkColorScheme(
      primary = brightPrimary,
      onPrimary = Color(0xFF0B1320),
      primaryContainer = primary.copy(alpha = 0.35f),
      onPrimaryContainer = Color(0xFFEAF2FF),
      secondary = brightSecondary,
      onSecondary = Color(0xFF071B18),
      secondaryContainer = secondary.copy(alpha = 0.28f),
      onSecondaryContainer = Color(0xFFDDF7F3),
      tertiary = brightTertiary,
      onTertiary = Color(0xFF241604),
      background = bg,
      onBackground = Color(0xFFECEEF2),
      surface = bg,
      onSurface = Color(0xFFECEEF2),
      surfaceVariant = surfaceContainer,
      onSurfaceVariant = Color(0xFFB8C0CC),
      surfaceContainerLow = surfaceContainer,
      surfaceContainer = surfaceContainer,
      surfaceContainerHigh = if (amoledBlack) Color(0xFF14171C) else Color(0xFF242A33),
      outline = Color(0xFF3A424E),
    )
  } else {
    val onPrimary = if (primary.luminance() > 0.45f) InkCharcoal else Color.White
    val onSecondary = if (secondary.luminance() > 0.45f) InkCharcoal else Color.White
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = lighten(primary, 0.82f),
      onPrimaryContainer = darken(primary, 0.35f),
      secondary = secondary,
      onSecondary = onSecondary,
      secondaryContainer = lighten(secondary, 0.80f),
      onSecondaryContainer = darken(secondary, 0.35f),
      tertiary = tertiary,
      onTertiary = Color.White,
      tertiaryContainer = lighten(tertiary, 0.82f),
      onTertiaryContainer = darken(tertiary, 0.35f),
      background = PaperCream,
      onBackground = InkCharcoal,
      surface = PaperCream,
      onSurface = InkCharcoal,
      surfaceVariant = PaperSurfaceVariant,
      onSurfaceVariant = Color(0xFF4C515A),
      surfaceContainerLow = Color(0xFFF6F3EC),
      surfaceContainer = Color(0xFFF2EFE7),
      surfaceContainerHigh = Color(0xFFEAE5DB),
      outline = Color(0xFFC9C2B6),
    )
  }
}

private fun lighten(color: Color, factor: Float): Color {
  val r = color.red + (1f - color.red) * factor
  val g = color.green + (1f - color.green) * factor
  val b = color.blue + (1f - color.blue) * factor
  return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

private fun darken(color: Color, factor: Float): Color {
  val r = color.red * (1f - factor)
  val g = color.green * (1f - factor)
  val b = color.blue * (1f - factor)
  return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

private fun shiftHue(color: Color, degrees: Float): Color {
  val hsv = FloatArray(3)
  android.graphics.Color.colorToHSV(color.toArgb(), hsv)
  hsv[0] = (hsv[0] + degrees + 360f) % 360f
  hsv[1] = (hsv[1] * 0.85f).coerceIn(0.25f, 0.9f)
  hsv[2] = hsv[2].coerceIn(0.4f, 0.85f)
  return Color(android.graphics.Color.HSVToColor(hsv))
}
