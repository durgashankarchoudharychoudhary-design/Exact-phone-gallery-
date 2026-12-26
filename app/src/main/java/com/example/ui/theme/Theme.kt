package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GalleryDarkColorScheme = darkColorScheme(
    primary = GalleryBlueDark,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = GalleryBlueContainerDark,
    onPrimaryContainer = OnGalleryBlueContainerDark,
    secondary = GalleryBlueDark,
    onSecondary = Color(0xFF062E6F),
    secondaryContainer = Color(0xFF283040),
    onSecondaryContainer = OnGalleryBlueContainerDark,
    background = SurfaceOledBlack,
    onBackground = OnSurfaceDark,
    surface = SurfaceOledBlack,
    onSurface = OnSurfaceDark,
    surfaceContainer = SurfaceSubtleDark,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainerHigh = Color(0xFF1A1A1D),
    surfaceContainerHighest = SurfaceVariantDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF2A2B2E),
    error = DestructiveRedDark,
    onError = Color(0xFF601410),
)

private val GalleryLightColorScheme = lightColorScheme(
    primary = GalleryBlueLight,
    onPrimary = Color.White,
    primaryContainer = GalleryBlueContainerLight,
    onPrimaryContainer = OnGalleryBlueContainerLight,
    secondary = GalleryBlueLight,
    onSecondary = Color.White,
    secondaryContainer = GalleryBlueContainerLight,
    onSecondaryContainer = OnGalleryBlueContainerLight,
    background = SurfaceWhite,
    onBackground = OnSurfaceLight,
    surface = SurfaceWhite,
    onSurface = OnSurfaceLight,
    surfaceContainer = SurfaceSubtleLight,
    surfaceContainerLow = Color(0xFFFCFCFD),
    surfaceContainerHigh = SurfaceVariantLight,
    surfaceContainerHighest = Color(0xFFE8EAED),
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFEAECEF),
    error = DestructiveRedLight,
    onError = Color.White,
)

private val GalleryShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GalleryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) GalleryDarkColorScheme else GalleryLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GalleryTypography,
        shapes = GalleryShapes,
        content = content,
    )
}
