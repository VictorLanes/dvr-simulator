package com.victorlanes.dvrsim.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta estilo central de monitoramento (fundo bem escuro, acento ciano)
val Bg = Color(0xFF0A0E14)
val Surface = Color(0xFF111823)
val SurfaceHi = Color(0xFF16202C)
val Accent = Color(0xFF2BB3FF)
val AccentDim = Color(0xFF1C6FA6)
val Ok = Color(0xFF19E68C)
val Rec = Color(0xFFFF4D4D)
val Warn = Color(0xFFFFC24B)
val TextHi = Color(0xFFEAF2FA)
val TextMut = Color(0xFF8CA0B3)
val Line = Color(0xFF263241)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF04121C),
    secondary = AccentDim,
    background = Bg,
    onBackground = TextHi,
    surface = Surface,
    onSurface = TextHi,
    surfaceVariant = SurfaceHi,
    onSurfaceVariant = TextMut,
    error = Rec,
    outline = Line
)

@Composable
fun SimuladorDVRTheme(content: @Composable () -> Unit) {
    // sempre escuro (padrão de sistemas de CFTV), independente do sistema
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography(),
        content = content
    )
}
