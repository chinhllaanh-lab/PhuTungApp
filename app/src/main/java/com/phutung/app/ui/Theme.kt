package com.phutung.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MinhNhatColors = lightColorScheme(
    primary = Color(0xFF0077E6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EAFF),
    onPrimaryContainer = Color(0xFF002447),
    secondary = Color(0xFF00A3FF),
    background = Color(0xFFF4F8FC),
    surface = Color.White
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MinhNhatColors, content = content)
}
