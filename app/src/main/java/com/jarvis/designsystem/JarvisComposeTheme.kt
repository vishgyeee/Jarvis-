package com.jarvis.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JarvisDarkColors = darkColorScheme(
    primary = Color(0xFF35DFFF),
    onPrimary = Color(0xFF00131A),
    secondary = Color(0xFF8CCFE5),
    background = Color(0xFF040914),
    onBackground = Color(0xFFD6EEF9),
    surface = Color(0xFF0A1B2B),
    onSurface = Color(0xFFD6EEF9),
    outline = Color(0xFF236A8B)
)

private val JarvisLightColors = lightColorScheme(
    primary = Color(0xFF0A6C8F),
    onPrimary = Color.White,
    secondary = Color(0xFF3F6072),
    background = Color(0xFFF2F7FB),
    onBackground = Color(0xFF10202B),
    surface = Color.White,
    onSurface = Color(0xFF10202B),
    outline = Color(0xFF9BC3D6)
)

/** Shared Compose theme; keeps the existing Jarvis palette while screens migrate. */
@Composable
fun JarvisComposeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) JarvisDarkColors else JarvisLightColors,
        content = content
    )
}

/** Reusable panel surface for future Compose feature screens. */
@Composable
fun JarvisPanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding)
        ) {
            content()
        }
    }
}
