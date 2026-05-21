package com.example.ui.theme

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

private val DarkColorScheme =
  darkColorScheme(
    primary = MpesaGreen,
    secondary = SafariGold,
    tertiary = LoanBlue,
    background = DarkBackground,
    surface = DarkSurface,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = TextWhite,
    onSurface = TextWhite
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Color(0xFF159955),
    secondary = Color(0xFFC49F0A),
    background = Color(0xFFF6FAF7),
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF141917),
    onSurface = Color(0xFF141917)
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force Dark mode as requested by "Elegant Dark" design theme
  dynamicColor: Boolean = false, // Disable dynamic colors to preserve customized brand styling
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> DarkColorScheme // Force Dark Scheme for the elegant dark app
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
