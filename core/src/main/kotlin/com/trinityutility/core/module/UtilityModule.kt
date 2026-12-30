package com.trinityutility.core.module

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Kontrakt, który implementuje każdy moduł Trinity Utility.
 *
 * Moduły nie znają się nawzajem ani nie znają powłoki aplikacji – zależą wyłącznie
 * od modułu :core. Dzięki temu zmiany w jednym module nie wpływają na pozostałe.
 */
interface UtilityModule {
    /** Stabilny identyfikator modułu (używany m.in. do zapamiętania wybranej zakładki). */
    val id: String

    /** Nazwa modułu widoczna w menu głównym i na pasku bocznym. */
    val title: String

    /** Krótki opis modułu prezentowany na kafelku menu głównego. */
    val description: String

    /** Ikona modułu prezentowana w menu głównym i na pasku bocznym. */
    val icon: ImageVector

    /** Zawartość modułu rysowana w obszarze roboczym powłoki. */
    @Composable
    fun Content(modifier: Modifier)
}
