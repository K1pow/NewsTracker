package com.group6.newstracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F4E5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE7F0),
    onPrimaryContainer = Color(0xFF062630),
    secondaryContainer = Color(0xFFD9E6EB),
    onSecondaryContainer = Color(0xFF13262D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CCFE0),
    onPrimary = Color(0xFF053542),
    primaryContainer = Color(0xFF1F4E5F),
    onPrimaryContainer = Color(0xFFCDE7F0),
    secondaryContainer = Color(0xFF33474F),
    onSecondaryContainer = Color(0xFFD9E6EB),
)

@Composable
fun NewsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
