package com.trinityutility.plan.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.trinityutility.core.theme.TrinityTypography
import com.trinityutility.plan.data.PlanFontStyle

// Czcionki używane w podglądzie dokumentu planu (zgodnie z wybranym stylem PDF).
// Cały interfejs aplikacji używa Carlito (TrinityTypography z modułu :core).
val LeagueSpartanFontFamily = FontFamily(
    Font(resource = "fonts/league_spartan.ttf", weight = FontWeight.Normal),
    Font(resource = "fonts/league_spartan_medium.ttf", weight = FontWeight.Medium),
    Font(resource = "fonts/league_spartan_bold.ttf", weight = FontWeight.SemiBold),
    Font(resource = "fonts/league_spartan_bold.ttf", weight = FontWeight.Bold)
)

val LatoFontFamily = FontFamily(
    Font(resource = "fonts/lato.ttf", weight = FontWeight.Normal),
    Font(resource = "fonts/lato.ttf", weight = FontWeight.Medium),
    Font(resource = "fonts/lato_black.ttf", weight = FontWeight.SemiBold),
    Font(resource = "fonts/lato_black.ttf", weight = FontWeight.Bold),
    Font(resource = "fonts/lato_black.ttf", weight = FontWeight.Black)
)

val FuturaPtFontFamily = FontFamily(
    Font(resource = "fonts/futura_pt_medium.ttf", weight = FontWeight.Normal),
    Font(resource = "fonts/futura_pt_medium.ttf", weight = FontWeight.Medium),
    Font(resource = "fonts/futura_pt_bold.ttf", weight = FontWeight.SemiBold),
    Font(resource = "fonts/futura_pt_bold.ttf", weight = FontWeight.Bold)
)

fun PlanFontStyle.toComposeFontFamily(): FontFamily = when (this) {
    PlanFontStyle.LEAGUE_SPARTAN -> LeagueSpartanFontFamily
    PlanFontStyle.LATO -> LatoFontFamily
    PlanFontStyle.FUTURA_PT -> FuturaPtFontFamily
}

/** Typografia modułu Plan Miesiąca = Carlito z motywu Trinity Utility. */
val PlanTypography: Typography = TrinityTypography
