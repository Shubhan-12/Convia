package com.shubhan.convia.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary              = ConviaPrimaryDark,
    onPrimary            = ConviaOnPrimaryDark,
    primaryContainer     = ConviaPrimaryContainerDark,
    onPrimaryContainer   = ConviaOnPrimaryContainerDark,
    secondary            = ConviaSecondaryDark,
    onSecondary          = ConviaOnSecondaryDark,
    secondaryContainer   = ConviaSecondaryContainerDark,
    onSecondaryContainer = ConviaOnSecondaryContainerDark,
    tertiary             = ConviaTertiaryDark,
    onTertiary           = ConviaOnTertiaryDark,
    tertiaryContainer    = ConviaTertiaryContainerDark,
    onTertiaryContainer  = ConviaOnTertiaryContainerDark,
    background           = ConviaBackgroundDark,
    onBackground         = ConviaOnBackgroundDark,
    surface              = ConviaSurfaceDark,
    onSurface            = ConviaOnSurfaceDark,
    surfaceVariant       = ConviaSurfaceVariantDark,
    onSurfaceVariant     = ConviaOnSurfaceVariantDark,
    outline              = ConviaOutlineDark,
    outlineVariant       = ConviaOutlineVariantDark,
    error                = ConviaErrorDark,
    onError              = ConviaOnPrimaryDark,
    errorContainer       = ConviaErrorContainerDark,
    onErrorContainer     = ConviaOnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary              = ConviaPrimaryLight,
    onPrimary            = ConviaOnPrimaryLight,
    primaryContainer     = ConviaPrimaryContainerLight,
    onPrimaryContainer   = ConviaOnPrimaryContainerLight,
    secondary            = ConviaSecondaryLight,
    onSecondary          = ConviaOnSecondaryLight,
    secondaryContainer   = ConviaSecondaryContainerLight,
    onSecondaryContainer = ConviaOnSecondaryContainerLight,
    tertiary             = ConviaTertiaryLight,
    onTertiary           = ConviaOnTertiaryLight,
    tertiaryContainer    = ConviaTertiaryContainerLight,
    onTertiaryContainer  = ConviaOnTertiaryContainerLight,
    background           = ConviaBackgroundLight,
    onBackground         = ConviaOnBackgroundLight,
    surface              = ConviaSurfaceLight,
    onSurface            = ConviaOnSurfaceLight,
    surfaceVariant       = ConviaSurfaceVariantLight,
    onSurfaceVariant     = ConviaOnSurfaceVariantLight,
    outline              = ConviaOutlineLight,
    outlineVariant       = ConviaOutlineVariantLight,
    error                = ConviaErrorLight,
    onError              = ConviaOnPrimaryLight,
    errorContainer       = ConviaErrorContainerLight,
    onErrorContainer     = ConviaOnErrorContainerLight
)

@Composable
fun ConviaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
