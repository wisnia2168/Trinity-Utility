package com.trinityutility.announcements

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.trinityutility.announcements.data.AnnouncementsRepository
import com.trinityutility.announcements.ui.AnnouncementsScreen
import com.trinityutility.announcements.ui.AnnouncementsViewModel
import com.trinityutility.core.module.UtilityModule
import com.trinityutility.core.platform.DesktopPlatform
import java.io.File

/**
 * Moduł „Ogłoszenia” – edycja i eksport ogłoszeń parafialnych do PDF A4
 * na szablonie parafii, z podglądem na żywo, automatyczną paginacją
 * (bez powtarzania nagłówka sekcji i z numeracją „Strona X z Y”)
 * oraz importem tekstu z PDF/TXT/CSV.
 * Niezależny od pozostałych modułów; korzysta wyłącznie z :core.
 */
class AnnouncementsModule : UtilityModule {
    override val id: String = "announcements"
    override val title: String = "Ogłoszenia"
    override val description: String = "Ogłoszenia parafialne, intencje i komunikaty."
    override val icon = Icons.AutoMirrored.Filled.ReceiptLong

    @Composable
    override fun Content(modifier: Modifier) {
        val viewModel = remember {
            val dataDir = File(DesktopPlatform.appDataDir(), "announcements")
                .apply { if (!exists()) mkdirs() }
            AnnouncementsViewModel(AnnouncementsRepository(File(dataDir, "announcements.json")))
        }
        DisposableEffect(viewModel) {
            onDispose { viewModel.close() }
        }
        AnnouncementsScreen(viewModel = viewModel, modifier = modifier)
    }
}
