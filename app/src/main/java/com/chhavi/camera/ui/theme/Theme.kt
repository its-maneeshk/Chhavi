package com.chhavi.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ChhaviDarkColors = darkColorScheme(
    primary = Color(0xFFFFA65C),
    onPrimary = Color(0xFF271300),
    background = Color(0xFF090A0C),
    onBackground = Color(0xFFF7F3EF),
    surface = Color(0xFF17191D),
    onSurface = Color(0xFFF7F3EF),
)

@Composable
fun ChhaviTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChhaviDarkColors,
        typography = androidx.compose.material3.Typography(),
        content = content,
    )
}
