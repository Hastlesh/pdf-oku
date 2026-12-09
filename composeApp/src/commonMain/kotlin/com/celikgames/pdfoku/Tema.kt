package com.celikgames.pdfoku

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object Renk {
    val Kirmizi = Color(0xFFE11D48)
    val Mercan = Color(0xFFFF7A59)
    val Bordo = Color(0xFFBE123C)
    val Yesil = Color(0xFF1BB26C)
    val Mavi = Color(0xFF2563EB)
    val Mor = Color(0xFF7C3AED)
    val Sari = Color(0xFFF59E0B)
    val ana = Brush.linearGradient(listOf(Mercan, Kirmizi, Bordo))
    val mavi = Brush.linearGradient(listOf(Color(0xFF60A5FA), Color(0xFF2563EB)))
    val yesil = Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF059669)))
    val mor = Brush.linearGradient(listOf(Color(0xFFA78BFA), Color(0xFF6D28D9)))
}

private val acik = lightColorScheme(
    primary = Renk.Kirmizi, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E8), onPrimaryContainer = Color(0xFF4C0519),
    secondary = Renk.Mercan,
    background = Color(0xFFF7F5F6), onBackground = Color(0xFF1C1416),
    surface = Color.White, onSurface = Color(0xFF1C1416),
    surfaceVariant = Color(0xFFF1EBED), onSurfaceVariant = Color(0xFF6B5B60),
    outline = Color(0xFFE2D6DA),
)

private val koyu = darkColorScheme(
    primary = Color(0xFFFF6B88), onPrimary = Color(0xFF4C0519),
    primaryContainer = Color(0xFF5B1325), onPrimaryContainer = Color(0xFFFFE4E8),
    secondary = Color(0xFFFF9C80),
    background = Color(0xFF121012), onBackground = Color(0xFFF1E9EB),
    surface = Color(0xFF1D191B), onSurface = Color(0xFFF1E9EB),
    surfaceVariant = Color(0xFF2B2427), onSurfaceVariant = Color(0xFFBFAFB4),
    outline = Color(0xFF3A3034),
)

@Composable
fun PdfTema(tema: String, icerik: @Composable () -> Unit) {
    val k = when (tema) { "koyu" -> true; "acik" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (k) koyu else acik, content = icerik)
}
