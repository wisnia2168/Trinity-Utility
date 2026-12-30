package com.trinityutility.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.trinityutility.announcements.AnnouncementsModule
import com.trinityutility.app.backup.AppBackupManager
import com.trinityutility.app.plan.PlanModule
import com.trinityutility.app.settings.SettingsScreen
import com.trinityutility.core.module.UtilityModule
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.core.settings.AppSettings
import com.trinityutility.core.settings.AppSettingsStore
import com.trinityutility.core.settings.WindowGeometry
import com.trinityutility.core.settings.WindowGeometryStorage
import com.trinityutility.core.theme.CarlitoFontFamily
import com.trinityutility.core.theme.SidebarBackground
import com.trinityutility.core.theme.SidebarDivider
import com.trinityutility.core.theme.SidebarMuted
import com.trinityutility.core.theme.SidebarSelected
import com.trinityutility.core.theme.SidebarText
import com.trinityutility.core.theme.SiteGold
import com.trinityutility.core.theme.TrinityTheme
import com.trinityutility.core.ui.loadImageBitmapResource
import com.trinityutility.statistics.StatisticsModule
import java.awt.Rectangle
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.system.exitProcess

/** Sekcje aplikacji dostępne z paska bocznego. */
private sealed interface AppDestination {
    data object Home : AppDestination
    data object Settings : AppDestination
    data class Module(val id: String) : AppDestination
}

fun main() {
    application(exitProcessOnExit = false) {
        var darkTheme by remember { mutableStateOf(true) }
        val settings by AppSettingsStore.settings.collectAsState()
        val savedGeometry = remember { loadInitialWindowGeometry() }
        val initialGeometry = remember(savedGeometry) { savedGeometry ?: WindowGeometry() }
        val savedFloatingBounds = remember(savedGeometry) {
            savedGeometry?.let {
                FloatingWindowBounds(it.x, it.y, it.width, it.height)
            }
        }
        val savedPlacement = remember(savedGeometry) {
            savedGeometry?.placement?.toComposePlacement()
        }
        // Zawsze startujemy jako zwykłe okno, a zapisane maksymalizowanie
        // stosujemy dopiero po ustabilizowaniu obramowania. Utworzenie okna od razu
        // zmaksymalizowanego powodowało, że AWT zapamiętywał błędne insety dekoracji
        // i po przywróceniu rozmiar okna dryfował o kilka pikseli.
        val windowState = rememberWindowState(
            placement = WindowPlacement.Floating,
            position = initialGeometry.x?.let { x ->
                initialGeometry.y?.let { y -> WindowPosition.Absolute(x.dp, y.dp) }
            } ?: WindowPosition.PlatformDefault,
            size = DpSize(initialGeometry.width.dp, initialGeometry.height.dp)
        )
        val lastFloatingBounds = remember {
            mutableStateOf(
                savedFloatingBounds ?: FloatingWindowBounds(
                    x = initialGeometry.x,
                    y = initialGeometry.y,
                    width = initialGeometry.width,
                    height = initialGeometry.height
                )
            )
        }
        // Zapisane swobodne granice do zastosowania po ustabilizowaniu obramowania okna.
        var pendingFloatingRestore by remember { mutableStateOf(savedFloatingBounds) }
        var floatingRestoreCompleted by remember { mutableStateOf(savedFloatingBounds == null) }
        var windowRef by remember { mutableStateOf<ComposeWindow?>(null) }
        val appIcon = rememberAppIconPainter()

        Window(
            onCloseRequest = {
                runCatching {
                    val liveWindow = windowRef
                    val currentBounds = if (
                        windowState.placement == WindowPlacement.Floating &&
                        !windowState.isMinimized &&
                        liveWindow?.isShowing == true &&
                        liveWindow.width > 0 && liveWindow.height > 0
                    ) {
                        liveWindow.bounds
                    } else {
                        null
                    }
                    WindowGeometryStorage.save(
                        windowState.currentGeometry(lastFloatingBounds.value, currentBounds)
                    )
                }
                exitApplication()
            },
            title = "Trinity Utility",
            icon = appIcon,
            state = windowState
        ) {
            val systemDensity = LocalDensity.current
            val scale = settings.scalePercent / 100f
            val composeWindow = window

            DisposableEffect(composeWindow) {
                windowRef = composeWindow
                onDispose {
                    if (windowRef === composeWindow) windowRef = null
                }
            }

            // Odtwórz dokładne swobodne granice okna dopiero, gdy AWT zna już rzeczywiste
            // obramowanie menedżera okien (inaczej rozmiar dryfowałby przy każdym starcie).
            LaunchedEffect(pendingFloatingRestore, windowState.placement, windowState.isMinimized) {
                val pending = pendingFloatingRestore ?: return@LaunchedEffect
                if (windowState.placement != WindowPlacement.Floating || windowState.isMinimized) {
                    return@LaunchedEffect
                }
                awaitWindowInsetsSettled(composeWindow)
                val current = composeWindow.bounds
                val target = Rectangle(
                    pending.x ?: current.x,
                    pending.y ?: current.y,
                    pending.width,
                    pending.height
                )
                if (current != target) {
                    composeWindow.bounds = target
                }
                lastFloatingBounds.value = FloatingWindowBounds(
                    x = target.x,
                    y = target.y,
                    width = target.width,
                    height = target.height
                )
                pendingFloatingRestore = null
                floatingRestoreCompleted = true
            }

            // Maksymalizację stosujemy chwilę po odtworzeniu swobodnych granic,
            // żeby zdarzenia menedżera okien (np. fokus po zmianie geometrii) nie nadpisały
            // świeżo ustawionego stanu okna.
            LaunchedEffect(floatingRestoreCompleted, savedPlacement) {
                if (!floatingRestoreCompleted) return@LaunchedEffect
                val targetPlacement = savedPlacement
                if (targetPlacement != null && targetPlacement != WindowPlacement.Floating) {
                    delay(150)
                    windowState.placement = targetPlacement
                }
            }

            // Zapamiętuj swobodne położenie i rozmiar okna (także zanim zostanie zmaksymalizowane).
            val restorePending = pendingFloatingRestore != null
            LaunchedEffect(
                restorePending,
                windowState.placement,
                windowState.isMinimized,
                windowState.position,
                windowState.size
            ) {
                if (
                    !restorePending &&
                    windowState.placement == WindowPlacement.Floating &&
                    !windowState.isMinimized
                ) {
                    val bounds = composeWindow.bounds
                    if (bounds.width > 0 && bounds.height > 0) {
                        lastFloatingBounds.value = FloatingWindowBounds(
                            x = bounds.x,
                            y = bounds.y,
                            width = bounds.width,
                            height = bounds.height
                        )
                    }
                }
            }

            var scaleEffectInitialized by remember { mutableStateOf(false) }

            // Okno rośnie proporcjonalnie do skali, ale nie wychodzi poza ekran.
            // Przy starcie nie nadpisujemy rozmiaru zapisanego przy zamknięciu poprzedniej sesji.
            LaunchedEffect(settings.scalePercent) {
                val firstRun = !scaleEffectInitialized
                scaleEffectInitialized = true
                if (firstRun && savedGeometry != null) return@LaunchedEffect
                val bounds = runCatching { window.graphicsConfiguration.bounds }.getOrNull()
                val currentDpW = windowState.size.width.value.takeIf { it > 0f } ?: 1440f
                val currentDpH = windowState.size.height.value.takeIf { it > 0f } ?: 900f
                val pxPerDpW = window.width.takeIf { it > 0 }?.div(currentDpW) ?: systemDensity.density
                val pxPerDpH = window.height.takeIf { it > 0 }?.div(currentDpH) ?: systemDensity.density
                val maxW = bounds?.width?.takeIf { it > 0 }?.div(pxPerDpW)?.times(0.96f)
                val maxH = bounds?.height?.takeIf { it > 0 }?.div(pxPerDpH)?.times(0.94f)
                val desiredW = minOf(1440f * scale, maxW ?: Float.MAX_VALUE)
                val desiredH = minOf(900f * scale, maxH ?: Float.MAX_VALUE)
                windowState.size = DpSize(
                    width = desiredW.coerceAtLeast(minOf(640f, desiredW)).dp,
                    height = desiredH.coerceAtLeast(minOf(480f, desiredH)).dp
                )
            }

            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = systemDensity.density * scale,
                    fontScale = systemDensity.fontScale
                )
            ) {
                TrinityTheme(darkTheme = darkTheme) {
                    TrinityApp(
                        darkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        settings = settings
                    )
                }
            }
        }
    }
    // Pozwól EDT/AWT dokończyć zwalnianie natywnego okna przed zakończeniem JVM.
    Thread.sleep(300)
    exitProcess(0)
}

@Composable
private fun rememberAppIconPainter(): Painter? {
    val bitmap = remember { loadImageBitmapResource("icons/trinity-app-icon.png") }
    return remember(bitmap) { bitmap?.let { BitmapPainter(it) } }
}

@Composable
private fun TrinityApp(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    settings: AppSettings
) {
    val modules = remember<List<UtilityModule>> {
        listOf(
            PlanModule(),
            AnnouncementsModule(),
            StatisticsModule()
        )
    }
    var destination by remember { mutableStateOf<AppDestination>(AppDestination.Home) }
    var showAboutPanel by remember { mutableStateOf(false) }
    val selectedModule = (destination as? AppDestination.Module)
        ?.let { current -> modules.firstOrNull { it.id == current.id } }

    // Automatyczne kopie zapasowe: sprawdzaj przy starcie i co minutę, czy minął wybrany odstęp.
    LaunchedEffect(
        settings.backupDirectory,
        settings.backupRegularEnabled,
        settings.backupIntervalDays,
        settings.backupRetentionCount
    ) {
        while (isActive) {
            val current = AppSettingsStore.current()
            val dirPath = current.backupDirectory.trim()
            val now = System.currentTimeMillis()
            if (dirPath.isNotEmpty() && AppBackupManager.shouldCreateScheduledBackup(current, now)) {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        AppBackupManager.createBackup(
                            dataDir = DesktopPlatform.appDataDir(),
                            backupDir = File(dirPath),
                            retention = current.backupRetentionCount,
                            now = now
                        )
                    }
                }
                if (result.isSuccess) {
                    AppSettingsStore.setLastBackupAt(now)
                }
            }
            delay(60_000)
        }
    }

    val topTitle: String
    val topSubtitle: String
    when (destination) {
        AppDestination.Home -> {
            topTitle = "Ekran główny"
            topSubtitle = "Wybierz moduł, aby rozpocząć"
        }
        AppDestination.Settings -> {
            topTitle = "Ustawienia"
            topSubtitle = "Skalowanie, domyślne miejsce zapisu plików i kopia zapasowa"
        }
        is AppDestination.Module -> {
            topTitle = selectedModule?.title ?: "Ekran główny"
            topSubtitle = selectedModule?.description ?: "Wybierz moduł, aby rozpocząć"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AppSidebar(
                modules = modules,
                destination = destination,
                onSelectHome = { destination = AppDestination.Home },
                onSelectModule = { destination = AppDestination.Module(it) },
                onOpenSettings = { destination = AppDestination.Settings },
                onOpenAbout = { showAboutPanel = true }
            )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            AppTopBar(
                title = topTitle,
                subtitle = topSubtitle,
                darkTheme = darkTheme,
                onToggleTheme = onToggleTheme
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (destination) {
                    AppDestination.Home -> {
                        HomeScreen(
                            modules = modules,
                            onOpenModule = { destination = AppDestination.Module(it.id) }
                        )
                    }

                    AppDestination.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            onScaleSelected = { percent ->
                                AppSettingsStore.setScalePercent(percent)
                            },
                            onDefaultSaveEnabledChange = { enabled ->
                                if (enabled) {
                                    val chosen = DesktopPlatform.chooseDirectory(
                                        title = "Wybierz domyślne miejsce zapisu plików",
                                        initialDirectory = settings.defaultSaveDirectory.ifBlank { null }
                                    )
                                    if (chosen != null) {
                                        AppSettingsStore.setDefaultSaveDirectory(
                                            enabled = true,
                                            directory = chosen.absolutePath
                                        )
                                    }
                                } else {
                                    AppSettingsStore.setDefaultSaveDirectory(enabled = false)
                                }
                            },
                            onChooseDefaultSaveDirectory = {
                                val chosen = DesktopPlatform.chooseDirectory(
                                    title = "Zmień domyślne miejsce zapisu plików",
                                    initialDirectory = settings.defaultSaveDirectory.ifBlank { null }
                                )
                                if (chosen != null) {
                                    AppSettingsStore.setDefaultSaveDirectory(
                                        enabled = true,
                                        directory = chosen.absolutePath
                                    )
                                }
                            }
                        )
                    }

                    is AppDestination.Module -> {
                        if (selectedModule != null) {
                            selectedModule.Content(Modifier.fillMaxSize())
                        } else {
                            HomeScreen(
                                modules = modules,
                                onOpenModule = { destination = AppDestination.Module(it.id) }
                            )
                        }
                    }
                }
            }
        }
        }
        if (showAboutPanel) {
            AboutPanel(onDismiss = { showAboutPanel = false })
        }
    }
}

@Composable
private fun AppSidebar(
    modules: List<UtilityModule>,
    destination: AppDestination,
    onSelectHome: () -> Unit,
    onSelectModule: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val brandSymbol = remember { loadImageBitmapResource("icons/trinity-symbol.png") }

    Column(
        modifier = Modifier
            .width(268.dp)
            .fillMaxHeight()
            .background(SidebarBackground)
    ) {
        // Nagłówek aplikacji
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 22.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1B1F23))
                    .border(1.dp, SidebarDivider, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (brandSymbol != null) {
                    Image(
                        bitmap = brandSymbol,
                        contentDescription = "Znak Trinity Utility",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Trinity Utility",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = CarlitoFontFamily,
                    color = SidebarText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Parafia Świętej Trójcy w Warszawie",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = CarlitoFontFamily,
                    color = SidebarMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SidebarDivider)
        )

        Text(
            text = "MODUŁY",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = CarlitoFontFamily,
            color = SidebarMuted,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 10.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SidebarItem(
                label = "Ekran główny",
                icon = Icons.Outlined.Home,
                selected = destination == AppDestination.Home,
                onClick = onSelectHome
            )
            modules.forEach { module ->
                SidebarItem(
                    label = module.title,
                    icon = module.icon,
                    selected = destination == AppDestination.Module(module.id),
                    onClick = { onSelectModule(module.id) }
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Ustawienia w lewym dolnym rogu, bezpośrednio nad wersją aplikacji.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            SidebarItem(
                label = "Ustawienia",
                icon = Icons.Outlined.Settings,
                selected = destination == AppDestination.Settings,
                onClick = onOpenSettings,
                modifier = Modifier.testTag("sidebar_settings_button")
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SidebarDivider)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Wersja 1.0.0 • GPL-3.0",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = CarlitoFontFamily,
                color = SidebarMuted
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, SidebarDivider)
            ) {
                IconButton(
                    onClick = onOpenAbout,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("sidebar_about_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Informacje o aplikacji",
                        tint = SiteGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SidebarSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) SiteGold else Color.Transparent)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) SiteGold else SidebarMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = CarlitoFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) SidebarText else SidebarMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppTopBar(
    title: String,
    subtitle: String,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = CarlitoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = CarlitoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (darkTheme) "Przełącz na jasny motyw" else "Przełącz na ciemny motyw",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeScreen(
    modules: List<UtilityModule>,
    onOpenModule: (UtilityModule) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Trinity Utility",
                style = MaterialTheme.typography.displaySmall,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Wybierz moduł, aby rozpocząć pracę",
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(40.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                modules.forEach { module ->
                    HomeModuleTile(
                        module = module,
                        onClick = { onOpenModule(module) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeModuleTile(
    module: UtilityModule,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(248.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = module.icon,
                    contentDescription = module.title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = module.title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = module.description,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 180.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Otwórz  →",
                style = MaterialTheme.typography.labelLarge,
                fontFamily = CarlitoFontFamily,
                color = SiteGold,
                textAlign = TextAlign.Center
            )
        }
    }
}

private enum class AboutPanelMode {
    ABOUT,
    LICENSE
}

@Composable
private fun AboutPanel(onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf(AboutPanelMode.ABOUT) }
    val logo = remember { loadImageBitmapResource("images/logo-pelne.png") }
    val licenseScrollState = rememberScrollState()
    val licenseText = remember {
        val stream = Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("texts/License.md")
            ?: ClassLoader.getSystemResourceAsStream("texts/License.md")
        stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: "Nie udało się wczytać tekstu licencji."
    }
    val licenseScrollbarStyle = ScrollbarStyle(
        minimalHeight = 24.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 300,
        unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    )
    val panelMaxWidth = if (mode == AboutPanelMode.LICENSE) 420.dp else 660.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = panelMaxWidth)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .testTag("about_panel")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (mode == AboutPanelMode.ABOUT) "O aplikacji" else "Licencja",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = CarlitoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("about_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Zamknij okno informacji",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (mode) {
                    AboutPanelMode.ABOUT -> {
                        Text(
                            text = "Trinity Utility – narzędzie open-source (GNU GPL-3.0).\n\n" +
                                "Autor: ks. Daniel Wiśniewski.\n\n" +
                                "Opracowano na potrzeby Parafii Ewangelicko-Augsburskiej Świętej Trójcy w Warszawie.\n\n" +
                                "Oprogramowanie dostarczane jest bez jakiejkolwiek gwarancji. " +
                                "Zobacz LICENSE lub gnu.org/licenses/gpl-3.0.html.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = CarlitoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("about_text")
                        )
                        if (logo != null) {
                            Image(
                                bitmap = logo,
                                contentDescription = "Logo Parafii Ewangelicko-Augsburskiej Świętej Trójcy w Warszawie",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .width(300.dp)
                                    .height(80.dp)
                                    .testTag("about_logo")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { mode = AboutPanelMode.LICENSE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("about_license_button")
                            ) {
                                Text("Licencja", fontFamily = CarlitoFontFamily)
                            }
                            Button(
                                onClick = { DesktopPlatform.openInBrowser("https://www.trojca.waw.pl/") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("about_website_button")
                            ) {
                                Text("Strona internetowa parafii", fontFamily = CarlitoFontFamily)
                            }
                        }
                    }

                    AboutPanelMode.LICENSE -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 540.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 14.dp)
                                    .verticalScroll(licenseScrollState)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = licenseText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = CarlitoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("about_license_text")
                                    )
                                }
                            }
                            if (licenseScrollState.maxValue > 0) {
                                VerticalScrollbar(
                                    adapter = rememberScrollbarAdapter(licenseScrollState),
                                    style = licenseScrollbarStyle,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .testTag("about_license_scrollbar")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
