package com.enssat.kanaquiz.mgaillar_adely.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Couleurs des trois lignes sur un panneau blanc.
val HiraganaLine = Color(0xFF0061A8)
val KatakanaLine = Color(0xFFB54708)
val KanjiLine = Color(0xFF8A2D6E)

// Un panneau de gare reste blanc et éclairé, même la nuit.
val SignBackground = Color.White
val SignInk = Color(0xFF17202B)
val SignInkMuted = Color(0xFF56606E)

/** Le quai en plein jour. */
val LightColorScheme = lightColorScheme(
    primary = HiraganaLine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E5F6),
    onPrimaryContainer = Color(0xFF00305A),
    secondary = Color(0xFF465366),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E5F6),
    onSecondaryContainer = Color(0xFF00305A),
    tertiary = KatakanaLine,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDDC4),
    onTertiaryContainer = Color(0xFF4A1B00),
    error = Color(0xFFB3201F),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF5A1414),
    background = Color(0xFFF3F5F7),
    onBackground = SignInk,
    surface = Color(0xFFF3F5F7),
    onSurface = SignInk,
    surfaceVariant = Color(0xFFE1E6EB),
    onSurfaceVariant = SignInkMuted,
    outline = Color(0xFF7A8594),
    outlineVariant = Color(0xFFC8D0D9),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE9EDF1),
    surfaceContainerHighest = Color(0xFFE1E6EB),
)

/** La gare de nuit. */
val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8CC4F5),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF0B4A7C),
    onPrimaryContainer = Color(0xFFD3E5F6),
    secondary = Color(0xFFB9C3D0),
    onSecondary = Color(0xFF232E3D),
    secondaryContainer = Color(0xFF0B4A7C),
    onSecondaryContainer = Color(0xFFD3E5F6),
    tertiary = Color(0xFFFFB27A),
    onTertiary = Color(0xFF4A1B00),
    tertiaryContainer = Color(0xFF7A3103),
    onTertiaryContainer = Color(0xFFFFDDC4),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF5A1414),
    errorContainer = Color(0xFF7D2222),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121A26),
    onBackground = Color(0xFFE6EBF1),
    surface = Color(0xFF121A26),
    onSurface = Color(0xFFE6EBF1),
    surfaceVariant = Color(0xFF2C394A),
    onSurfaceVariant = Color(0xFFB9C3D0),
    outline = Color(0xFF8794A5),
    outlineVariant = Color(0xFF3B4A5E),
    surfaceContainerLowest = Color(0xFF0D141E),
    surfaceContainerLow = Color(0xFF182230),
    surfaceContainer = Color(0xFF1E2937),
    surfaceContainerHigh = Color(0xFF263345),
    surfaceContainerHighest = Color(0xFF2C394A),
)

/** Couleurs propres à l'app, absentes de Material : les trois lignes et la bonne réponse. */
data class RailColors(
    val hiragana: Color,
    val katakana: Color,
    val kanji: Color,
    val correctContainer: Color,
    val onCorrectContainer: Color,
)

val LightRailColors = RailColors(
    hiragana = HiraganaLine, katakana = KatakanaLine, kanji = KanjiLine,
    correctContainer = Color(0xFFC9EFD5), onCorrectContainer = Color(0xFF103C24),
)

val DarkRailColors = RailColors(
    hiragana = Color(0xFF8CC4F5), katakana = Color(0xFFFFB27A), kanji = Color(0xFFF0A3D6),
    correctContainer = Color(0xFF1C5A38), onCorrectContainer = Color(0xFFC9EFD5),
)

val LocalRailColors = staticCompositionLocalOf { LightRailColors }
