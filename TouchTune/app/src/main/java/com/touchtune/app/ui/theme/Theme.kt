package com.touchtune.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// ── 深色配色方案 ─────────────────────────────────────────────────────────────
private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = DarkOnPrimary,
    primaryContainer = PrimaryVariant,
    onPrimaryContainer = DarkOnBackground,
    secondary = Secondary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = SecondaryVariant,
    onSecondaryContainer = DarkOnBackground,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurface,
    error = ErrorRed,
)

// ── 浅色配色方案 ─────────────────────────────────────────────────────────────
private val LightPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFDDE1FF)
private val LightOnPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF001160)
private val LightSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFEADDFF)
private val LightOnSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF21005D)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = Secondary,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurface,
    error = ErrorRed,
)

/**
 * TouchTune 全局主题
 * @param darkTheme 是否使用深色主题，默认跟随系统
 * @param dynamicColor 是否使用 Android 12+ 动态取色（默认关闭，保持品牌色）
 */
@Composable
fun TouchTuneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TouchTuneTypography,
        content = content
    )
}

// 移除不再需要的私有 Color 函数
