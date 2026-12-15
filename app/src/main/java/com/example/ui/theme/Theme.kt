package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AppThemeMode

private val CockpitDarkColorScheme = darkColorScheme(
  primary = AmberRadio,
  onPrimary = Color(0xFF1F1400),
  primaryContainer = AmberDim,
  onPrimaryContainer = AmberGlow,
  secondary = CyanWave,
  onSecondary = Color(0xFF00242B),
  secondaryContainer = CyanDeep,
  onSecondaryContainer = CyanBright,
  tertiary = SignalEmerald,
  onTertiary = Color(0xFF002618),
  tertiaryContainer = SignalEmeraldContainer,
  onTertiaryContainer = Color(0xFFA7F3D0),
  error = SignalRose,
  onError = Color.White,
  errorContainer = SignalRoseContainer,
  onErrorContainer = Color(0xFFFECDD3),
  background = CockpitObsidian,
  onBackground = TextPrimaryDark,
  surface = CockpitSurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = CockpitCard,
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLowest = CockpitObsidian,
  surfaceContainerLow = CockpitSurface,
  surfaceContainer = CockpitCard,
  surfaceContainerHigh = CockpitCardElevated,
  surfaceContainerHighest = Color(0xFF253044),
  outline = BorderDark,
  outlineVariant = BorderSubtleDark,
)

private val AmoledBlackColorScheme = darkColorScheme(
  primary = AmberRadio,
  onPrimary = Color(0xFF1F1400),
  primaryContainer = AmberDim,
  onPrimaryContainer = AmberGlow,
  secondary = CyanWave,
  onSecondary = Color(0xFF00242B),
  secondaryContainer = CyanDeep,
  onSecondaryContainer = CyanBright,
  tertiary = SignalEmerald,
  onTertiary = Color(0xFF002618),
  tertiaryContainer = SignalEmeraldContainer,
  onTertiaryContainer = Color(0xFFA7F3D0),
  error = SignalRose,
  onError = Color.White,
  errorContainer = SignalRoseContainer,
  onErrorContainer = Color(0xFFFECDD3),
  background = Color.Black,
  onBackground = TextPrimaryDark,
  surface = Color.Black,
  onSurface = TextPrimaryDark,
  surfaceVariant = Color(0xFF0C0F14),
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLowest = Color.Black,
  surfaceContainerLow = Color(0xFF06080C),
  surfaceContainer = Color(0xFF0D1118),
  surfaceContainerHigh = Color(0xFF141A24),
  surfaceContainerHighest = Color(0xFF1C2330),
  outline = Color(0xFF242E3E),
  outlineVariant = Color(0xFF151C28),
)

private val DaylightLightColorScheme = lightColorScheme(
  primary = AmberLightPrimary,
  onPrimary = Color.White,
  primaryContainer = AmberLightContainer,
  onPrimaryContainer = Color(0xFF451A03),
  secondary = CyanLightSecondary,
  onSecondary = Color.White,
  secondaryContainer = CyanLightContainer,
  onSecondaryContainer = Color(0xFF083344),
  tertiary = Color(0xFF059669),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFD1FAE5),
  onTertiaryContainer = Color(0xFF064E3B),
  error = Color(0xFFE11D48),
  onError = Color.White,
  errorContainer = Color(0xFFFFE4E6),
  onErrorContainer = Color(0xFF881337),
  background = DaylightAlabaster,
  onBackground = TextPrimaryLight,
  surface = DaylightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = DaylightCard,
  onSurfaceVariant = TextSecondaryLight,
  surfaceContainerLowest = Color.White,
  surfaceContainerLow = Color(0xFFF8FAFC),
  surfaceContainer = DaylightCard,
  surfaceContainerHigh = Color(0xFFE2E8F0),
  surfaceContainerHighest = Color(0xFFCBD5E1),
  outline = BorderLight,
  outlineVariant = Color(0xFFE2E8F0),
)

val WaveDeckShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun WaveDeckTheme(
  darkTheme: Boolean = true,
  themeMode: AppThemeMode = if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
  content: @Composable () -> Unit,
) {
  val colorScheme = when (themeMode) {
    AppThemeMode.DARK -> CockpitDarkColorScheme
    AppThemeMode.AMOLED -> AmoledBlackColorScheme
    AppThemeMode.LIGHT -> DaylightLightColorScheme
  }
  val isDark = themeMode != AppThemeMode.LIGHT

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = WaveDeckTypography,
    shapes = WaveDeckShapes,
    content = content,
  )
}
