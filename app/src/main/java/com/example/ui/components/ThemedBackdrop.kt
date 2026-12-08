package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.EmulatorSettings

@Composable
fun ThemedBackdropContainer(
    settings: EmulatorSettings,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBg = MaterialTheme.colorScheme.background
    val hasCustomImage = !settings.customBackgroundUri.isNullOrBlank()
    val blurModifier = if (settings.backgroundBlurDp > 0.5f && (hasCustomImage || settings.useBuiltInBackdrop)) {
        Modifier.blur(settings.backgroundBlurDp.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        if (hasCustomImage) {
            AsyncImage(
                model = Uri.parse(settings.customBackgroundUri),
                contentDescription = "Wallpaper kustom pengguna",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
        } else if (settings.useBuiltInBackdrop) {
            Image(
                painter = painterResource(id = R.drawable.img_aetherv_backdrop_1796721679687),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = when (settings.themeMode) {
                    AppThemeMode.BLACK -> 0.42f
                    AppThemeMode.GRAY -> 0.34f
                    AppThemeMode.WHITE -> 0.14f
                },
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
        }

        if (hasCustomImage || settings.useBuiltInBackdrop) {
            val scrimColor = when (settings.themeMode) {
                AppThemeMode.BLACK -> Color(0xFF06070A)
                AppThemeMode.WHITE -> Color(0xFFF6F7F9)
                AppThemeMode.GRAY -> Color(0xFF23262C)
            }
            val effectiveAlpha = if (hasCustomImage) {
                settings.backgroundDimAlpha.coerceIn(0.15f, 0.90f)
            } else {
                when (settings.themeMode) {
                    AppThemeMode.WHITE -> 0.72f
                    AppThemeMode.GRAY -> 0.56f
                    AppThemeMode.BLACK -> 0.48f
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                scrimColor.copy(alpha = (effectiveAlpha * 0.9f).coerceIn(0f, 1f)),
                                scrimColor.copy(alpha = effectiveAlpha),
                                scrimColor.copy(alpha = (effectiveAlpha + 0.14f).coerceIn(0f, 0.95f))
                            )
                        )
                    )
            )
        }

        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            content()
        }
    }
}
