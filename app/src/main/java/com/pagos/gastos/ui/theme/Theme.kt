package com.pagos.gastos.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Green = Color(0xFF1B8A5A)
private val GreenDark = Color(0xFF7DDBA8)
private val Teal = Color(0xFF2B6C7E)

private val LightColors =
    lightColorScheme(
        primary = Green,
        secondary = Teal,
        tertiary = Color(0xFFB4632A)
    )

private val DarkColors =
    darkColorScheme(
        primary = GreenDark,
        secondary = Color(0xFF8FCFE0),
        tertiary = Color(0xFFFFB68A)
    )

@Composable
fun GastosTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val colors =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> DarkColors
            else -> LightColors
        }
    MaterialTheme(colorScheme = colors, content = content)
}
