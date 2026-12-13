package com.cafeboober.naver.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Modo oscuro por defecto (y único): menos deslumbramiento de noche y menos batería en OLED. */
private val Dark = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color.Black,
    secondary = Color(0xFFFFB300),
    background = Color.Black,
    surface = Color(0xFF0E1114),
    onSurface = Color.White,
    error = Color(0xFFFF5252),
)

@Composable
fun CafeTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Dark, content = content)
