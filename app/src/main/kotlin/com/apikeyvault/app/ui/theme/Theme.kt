package com.apikeyvault.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.apikeyvault.app.model.ThemeMode

val LocalVaultDarkTheme = compositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
  primary = primaryDark,
  onPrimary = onPrimaryDark,
  primaryContainer = primaryContainerDark,
  onPrimaryContainer = onPrimaryContainerDark,
  secondary = secondaryDark,
  onSecondary = onSecondaryDark,
  secondaryContainer = secondaryContainerDark,
  onSecondaryContainer = onSecondaryContainerDark,
  tertiary = tertiaryDark,
  onTertiary = onTertiaryDark,
  tertiaryContainer = tertiaryContainerDark,
  onTertiaryContainer = onTertiaryContainerDark,
  background = backgroundDark,
  onBackground = onBackgroundDark,
  surface = surfaceDark,
  onSurface = onSurfaceDark,
  surfaceVariant = surfaceVariantDark,
  onSurfaceVariant = onSurfaceVariantDark,
  outline = outlineDark,
  error = errorDark,
  errorContainer = errorContainerDark,
  onErrorContainer = onErrorContainerDark,
)

private val LightColorScheme = lightColorScheme(
  primary = primaryLight,
  onPrimary = onPrimaryLight,
  primaryContainer = primaryContainerLight,
  onPrimaryContainer = onPrimaryContainerLight,
  secondary = secondaryLight,
  onSecondary = onSecondaryLight,
  secondaryContainer = secondaryContainerLight,
  onSecondaryContainer = onSecondaryContainerLight,
  tertiary = tertiaryLight,
  onTertiary = onTertiaryLight,
  tertiaryContainer = tertiaryContainerLight,
  onTertiaryContainer = onTertiaryContainerLight,
  background = backgroundLight,
  onBackground = onBackgroundLight,
  surface = surfaceLight,
  onSurface = onSurfaceLight,
  surfaceVariant = surfaceVariantLight,
  onSurfaceVariant = onSurfaceVariantLight,
  outline = outlineLight,
  error = errorLight,
  errorContainer = errorContainerLight,
  onErrorContainer = onErrorContainerLight,
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
  ThemeMode.SYSTEM -> isSystemInDarkTheme()
  ThemeMode.DARK -> true
  ThemeMode.LIGHT -> false
}

@Composable
private fun animateThemeColor(target: Color): Color {
  val animated by animateColorAsState(
    targetValue = target,
    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
    label = "themeColor",
  )
  return animated
}

@Composable
private fun ColorScheme.animated(): ColorScheme = copy(
  primary = animateThemeColor(primary),
  onPrimary = animateThemeColor(onPrimary),
  primaryContainer = animateThemeColor(primaryContainer),
  onPrimaryContainer = animateThemeColor(onPrimaryContainer),
  secondary = animateThemeColor(secondary),
  onSecondary = animateThemeColor(onSecondary),
  secondaryContainer = animateThemeColor(secondaryContainer),
  onSecondaryContainer = animateThemeColor(onSecondaryContainer),
  tertiary = animateThemeColor(tertiary),
  onTertiary = animateThemeColor(onTertiary),
  tertiaryContainer = animateThemeColor(tertiaryContainer),
  onTertiaryContainer = animateThemeColor(onTertiaryContainer),
  background = animateThemeColor(background),
  onBackground = animateThemeColor(onBackground),
  surface = animateThemeColor(surface),
  onSurface = animateThemeColor(onSurface),
  surfaceVariant = animateThemeColor(surfaceVariant),
  onSurfaceVariant = animateThemeColor(onSurfaceVariant),
  outline = animateThemeColor(outline),
)

@Composable
fun APIKeyVaultTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val targetScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val animatedScheme = targetScheme.animated()

  CompositionLocalProvider(LocalVaultDarkTheme provides darkTheme) {
    MaterialTheme(
      colorScheme = animatedScheme,
      typography = Typography,
      content = content,
    )
  }
}
