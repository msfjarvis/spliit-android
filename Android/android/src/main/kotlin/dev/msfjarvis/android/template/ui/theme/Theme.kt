/*
 * Copyright © Harsh Shandilya.
 * Use of this source code is governed by an MIT-style
 * license that can be found in the LICENSE file or at
 * https://opensource.org/licenses/MIT.
 */
package dev.msfjarvis.android.template.ui.theme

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

/** Spliit's emerald and coral, used only where the platform has no wallpaper palette of its own. */
private val Emerald = Color(0xFF059669)
private val EmeraldBright = Color(0xFF10B981)
private val Coral = Color(0xFFBE185D)
private val CoralBright = Color(0xFFEC4899)
private val EmeraldSurface = Color(0xFFF5FBF8)
private val EmeraldSurfaceDark = Color(0xFF0B1411)

private val LightScheme =
  lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECFDF5),
    onPrimaryContainer = Color(0xFF00281C),
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF3F0A21),
    tertiary = Color(0xFF047857),
    background = EmeraldSurface,
    surface = EmeraldSurface,
    surfaceVariant = Color(0xFFE6F0EC),
  )

private val DarkScheme =
  darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF00281C),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = CoralBright,
    onSecondary = Color(0xFF3F0A21),
    secondaryContainer = Color(0xFF831843),
    onSecondaryContainer = Color(0xFFFBCFE8),
    tertiary = Color(0xFF34D399),
    background = EmeraldSurfaceDark,
    surface = EmeraldSurfaceDark,
    surfaceVariant = Color(0xFF1C2B26),
  )

/**
 * Material You where the device offers it, Spliit's own palette where it does not. Dynamic colour
 * is the default because a phone that has been themed by its owner should not be argued with.
 */
@Composable
fun SpliitTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      darkTheme -> DarkScheme
      else -> LightScheme
    }
  MaterialTheme(colorScheme = colorScheme, content = content)
}
