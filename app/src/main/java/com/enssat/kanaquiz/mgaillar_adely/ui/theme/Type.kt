package com.enssat.kanaquiz.mgaillar_adely.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import com.enssat.kanaquiz.mgaillar_adely.R

/** Les caractères japonais, absents de Barlow, sont affichés avec la police du système. */
private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)

private fun TextStyle.barlow(weight: FontWeight) = copy(fontFamily = Barlow, fontWeight = weight)

val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.barlow(FontWeight.Bold),
        displayMedium = displayMedium.barlow(FontWeight.Bold),
        displaySmall = displaySmall.barlow(FontWeight.Bold),
        headlineLarge = headlineLarge.barlow(FontWeight.Bold),
        headlineMedium = headlineMedium.barlow(FontWeight.Bold),
        headlineSmall = headlineSmall.barlow(FontWeight.SemiBold),
        titleLarge = titleLarge.barlow(FontWeight.SemiBold),
        titleMedium = titleMedium.barlow(FontWeight.SemiBold),
        titleSmall = titleSmall.barlow(FontWeight.SemiBold),
        bodyLarge = bodyLarge.barlow(FontWeight.Normal),
        bodyMedium = bodyMedium.barlow(FontWeight.Normal),
        bodySmall = bodySmall.barlow(FontWeight.Normal),
        labelLarge = labelLarge.barlow(FontWeight.SemiBold),
        labelMedium = labelMedium.barlow(FontWeight.SemiBold),
        labelSmall = labelSmall.barlow(FontWeight.SemiBold),
    )
}

/** Force les formes japonaises des kanji : sans cela, Android peut choisir la variante chinoise. */
fun TextStyle.japanese() = copy(localeList = LocaleList("ja"))
