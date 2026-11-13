package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme =
  lightColorScheme(
    primary = BrandBlue,
    onPrimary = SurfacePure,
    background = BackgroundCream,
    onBackground = TextOnSurface,
    surface = SurfacePure,
    onSurface = TextOnSurface,
    surfaceVariant = SecondaryContainer,
    outline = BorderMuted
  )

@Composable
fun PeterChapatiTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = LightColorScheme,
    typography = Typography,
    content = content
  )
}
