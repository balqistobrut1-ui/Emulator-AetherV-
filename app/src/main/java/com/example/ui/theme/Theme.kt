package com.example.ui.theme

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.model.AppThemeMode

private val BlackColorScheme = darkColorScheme(
    primary = BlackPrimary,
    onPrimary = BlackOnPrimary,
    primaryContainer = Color(0xFF1F2937),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = BlackSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = Color(0xFFDBEAFE),
    background = BlackBackground,
    onBackground = BlackOnSurface,
    surface = BlackSurface,
    onSurface = BlackOnSurface,
    surfaceVariant = BlackSurfaceVariant,
    onSurfaceVariant = BlackOnSurfaceVariant,
    outline = BlackOutline
)

private val WhiteColorScheme = lightColorScheme(
    primary = WhitePrimary,
    onPrimary = WhiteOnPrimary,
    primaryContainer = Color(0xFFE2E8F0),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = WhiteSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    background = WhiteBackground,
    onBackground = WhiteOnSurface,
    surface = WhiteSurface,
    onSurface = WhiteOnSurface,
    surfaceVariant = WhiteSurfaceVariant,
    onSurfaceVariant = WhiteOnSurfaceVariant,
    outline = WhiteOutline
)

private val GrayColorScheme = darkColorScheme(
    primary = GrayPrimary,
    onPrimary = GrayOnPrimary,
    primaryContainer = Color(0xFF434956),
    onPrimaryContainer = Color(0xFFF8FAFC),
    secondary = GraySecondary,
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF2B4162),
    onSecondaryContainer = Color(0xFFE0F2FE),
    background = GrayBackground,
    onBackground = GrayOnSurface,
    surface = GraySurface,
    onSurface = GrayOnSurface,
    surfaceVariant = GraySurfaceVariant,
    onSurfaceVariant = GrayOnSurfaceVariant,
    outline = GrayOutline
)

private val AetherVShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalCardGlassAlpha = staticCompositionLocalOf { 0.86f }

@Composable
fun AetherVTheme(
    themeMode: AppThemeMode = AppThemeMode.BLACK,
    cardGlassAlpha: Float = 0.86f,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.BLACK -> BlackColorScheme
        AppThemeMode.WHITE -> WhiteColorScheme
        AppThemeMode.GRAY -> GrayColorScheme
    }

    val isLight = themeMode == AppThemeMode.WHITE
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = isLight
                isAppearanceLightNavigationBars = isLight
                // Full-screen (immersive) for the whole app: hide the status bar and the back/home/recents
                // bar. A swipe from the screen edge reveals them briefly and they hide again by themselves.
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Draw into the notch / punch-hole area instead of leaving a black strip.
                val cutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                if (window.attributes.layoutInDisplayCutoutMode != cutoutMode) {
                    window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = cutoutMode }
                }
            }
        }
    }

    CompositionLocalProvider(LocalCardGlassAlpha provides cardGlassAlpha) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AetherVTypography,
            shapes = AetherVShapes,
            content = content
        )
    }
}
