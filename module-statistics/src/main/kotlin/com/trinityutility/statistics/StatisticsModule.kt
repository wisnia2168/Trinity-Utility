package com.trinityutility.statistics

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.trinityutility.core.module.UtilityModule
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.statistics.data.StatisticsRepository
import com.trinityutility.statistics.ui.StatisticsScreen
import com.trinityutility.statistics.ui.StatisticsViewModel
import java.io.File

/**
 * Moduł „Statystyka” – miesięczne tabele frekwencji na nabożeństwach.
 * Pozwala dodawać i usuwać tabele miesięcy, edytować wpisy bezpośrednio
 * w podglądzie dokumentu (data z kalendarza, nazwa, godzina z podpowiedziami,
 * liczby z automatycznym sumowaniem kolumn Trójca/Tabita/Włochy) oraz
 * eksportować aktualnie wyświetlaną tabelę do PDF w układzie `Statystyka.pdf`.
 * Niezależny od pozostałych modułów; korzysta wyłącznie z :core.
 */
class StatisticsModule : UtilityModule {
    override val id: String = "statistics"
    override val title: String = "Statystyka"
    override val description: String = "Statystyki parafii i zestawienia miesięczne."
    override val icon = Icons.Filled.TableChart

    @Composable
    override fun Content(modifier: Modifier) {
        val viewModel = remember {
            val dataDir = File(DesktopPlatform.appDataDir(), "statistics").apply { if (!exists()) mkdirs() }
            StatisticsViewModel(StatisticsRepository(File(dataDir, "statistics.db")))
        }
        DisposableEffect(viewModel) {
            onDispose { viewModel.close() }
        }
        StatisticsScreen(viewModel = viewModel, modifier = modifier)
    }
}
