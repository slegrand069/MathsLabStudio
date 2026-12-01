package com.studiostefan.mathslabstudio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Mint = Color(0xFF66E0A3)
private val Night = Color(0xFF000000)
private val Surface = Color(0xFF1F1F1F)
private val Muted = Color(0xFFD0D0D0)

@Composable
fun MathsLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mint,
            onPrimary = Night,
            background = Night,
            onBackground = Color(0xFFD0D0D0),
            surface = Surface,
            onSurface = Color(0xFFD0D0D0),
            secondary = Muted,
        ),
        content = content,
    )
}
