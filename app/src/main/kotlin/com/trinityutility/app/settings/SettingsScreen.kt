package com.trinityutility.app.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trinityutility.app.backup.AppBackupManager
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.core.settings.AppSettings
import com.trinityutility.core.settings.AppSettingsStore
import com.trinityutility.core.theme.CarlitoFontFamily
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ekran ustawień aplikacji (dostępny z lewego dolnego przycisku „Ustawienia”).
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onScaleSelected: (Int) -> Unit,
    onDefaultSaveEnabledChange: (Boolean) -> Unit,
    onChooseDefaultSaveDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingImportFile by remember { mutableStateOf<File?>(null) }
    var backupBusy by remember { mutableStateOf(false) }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun createBackupNow() {
        val current = AppSettingsStore.current()
        val dirPath = current.backupDirectory.trim()
        if (dirPath.isEmpty()) {
            showMessage("Najpierw wybierz miejsce kopii zapasowej.")
            return
        }
        if (backupBusy) return
        backupBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    AppBackupManager.createBackup(
                        dataDir = DesktopPlatform.appDataDir(),
                        backupDir = File(dirPath),
                        retention = current.backupRetentionCount
                    )
                }
            }
            backupBusy = false
            result.onSuccess { created ->
                AppSettingsStore.setLastBackupAt(created.createdAtMillis)
                showMessage("Utworzono kopię zapasową: ${created.file.name}")
            }.onFailure { error ->
                showMessage(
                    "Nie udało się utworzyć kopii zapasowej: ${error.message ?: "nieznany błąd"}"
                )
            }
        }
    }

    fun importBackup(file: File) {
        if (backupBusy) return
        backupBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { AppBackupManager.importBackup(DesktopPlatform.appDataDir(), file) }
            }
            backupBusy = false
            result.onSuccess {
                showMessage("Zaimportowano kopię zapasową.")
            }.onFailure { error ->
                showMessage(
                    "Nie udało się zaimportować kopii zapasowej: ${error.message ?: "nieznany błąd"}"
                )
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 28.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Ustawienia",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = CarlitoFontFamily,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Dostosuj wygląd aplikacji, sposób zapisywania plików i kopie zapasowe danych.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = CarlitoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ScalingSection(
                    scalePercent = settings.scalePercent,
                    onScaleSelected = onScaleSelected
                )

                DefaultSaveDirectorySection(
                    settings = settings,
                    onDefaultSaveEnabledChange = onDefaultSaveEnabledChange,
                    onChooseDefaultSaveDirectory = onChooseDefaultSaveDirectory
                )

                BackupSection(
                    settings = settings,
                    busy = backupBusy,
                    onChooseBackupDirectory = {
                        val chosen = DesktopPlatform.chooseDirectory(
                            title = "Wybierz miejsce kopii zapasowej",
                            initialDirectory = settings.backupDirectory.ifBlank { null }
                        )
                        if (chosen != null) {
                            AppSettingsStore.setBackupDirectory(chosen.absolutePath)
                            showMessage("Ustawiono miejsce kopii zapasowej.")
                        }
                    },
                    onBackupNow = { createBackupNow() },
                    onBackupRegularEnabledChange = { AppSettingsStore.setBackupRegularEnabled(it) },
                    onBackupIntervalChange = { AppSettingsStore.setBackupIntervalDays(it) },
                    onBackupRetentionChange = { AppSettingsStore.setBackupRetentionCount(it) },
                    onImportBackup = {
                        val file = DesktopPlatform.openFile(
                            title = "Importuj kopię zapasową",
                            extensions = listOf(AppBackupManager.BACKUP_FILE_EXTENSION)
                        )
                        if (file != null) pendingImportFile = file
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    pendingImportFile?.let { file ->
        AlertDialog(
            onDismissRequest = { if (!backupBusy) pendingImportFile = null },
            title = {
                Text("Import kopii zapasowej", fontFamily = CarlitoFontFamily)
            },
            text = {
                Text(
                    "Import z pliku „${file.name}” zastąpi wszystkie dane modułów: " +
                        "Plan miesiąca, Ogłoszenia i Statystyka. Kontynuować?",
                    fontFamily = CarlitoFontFamily
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImportFile = null
                        importBackup(file)
                    },
                    enabled = !backupBusy
                ) {
                    Text("Importuj", fontFamily = CarlitoFontFamily)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingImportFile = null },
                    enabled = !backupBusy
                ) {
                    Text("Anuluj", fontFamily = CarlitoFontFamily)
                }
            }
        )
    }
}

@Composable
private fun ScalingSection(
    scalePercent: Int,
    onScaleSelected: (Int) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SectionHeader(
                    icon = Icons.Outlined.ZoomIn,
                    title = "Skalowanie aplikacji",
                    description = "Wybierz rozmiar całego interfejsu. Dostępne wartości od 100% do 250% co 25%."
                )
            }
            Box {
                OutlinedButton(
                    onClick = { menuExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .width(150.dp)
                        .testTag("settings_scale_selector")
                ) {
                    Text(
                        text = "$scalePercent%",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = CarlitoFontFamily,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Rozwiń listę skalowania",
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.width(150.dp)
                ) {
                    AppSettings.SCALE_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$option%",
                                    fontFamily = CarlitoFontFamily,
                                    fontWeight = if (option == scalePercent) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onScaleSelected(option)
                            },
                            leadingIcon = {
                                if (option == scalePercent) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Wybrane",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Spacer(Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier.testTag("settings_scale_option_$option")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultSaveDirectorySection(
    settings: AppSettings,
    onDefaultSaveEnabledChange: (Boolean) -> Unit,
    onChooseDefaultSaveDirectory: () -> Unit
) {
    val selectedDir = remember(settings.defaultSaveDirectory) {
        settings.defaultSaveDirectory.takeIf { it.isNotBlank() }?.let(::File)
    }
    val directoryExists = selectedDir?.isDirectory == true

    SettingsCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionHeader(
                icon = Icons.Outlined.FolderOpen,
                title = "Domyślne miejsce zapisu plików",
                description = "Gdy opcja jest włączona, wygenerowane pliki (PDF, JSON) są zapisywane od razu w wybranym folderze – bez pytania o lokalizację.",
                trailing = {
                    Switch(
                        checked = settings.useDefaultSaveDirectory,
                        onCheckedChange = onDefaultSaveEnabledChange,
                        modifier = Modifier.testTag("settings_default_save_switch")
                    )
                }
            )

            Spacer(Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (settings.useDefaultSaveDirectory) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Wybrany folder",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = CarlitoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = selectedDir?.absolutePath ?: "Nie wybrano folderu",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = CarlitoFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("settings_default_save_path")
                            )
                            if (selectedDir != null && !directoryExists) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Folder nie istnieje – przy eksporcie pojawi się okno wyboru miejsca.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = CarlitoFontFamily,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onChooseDefaultSaveDirectory,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            modifier = Modifier.testTag("settings_change_folder_button")
                        ) {
                            Text("Zmień folder…", fontFamily = CarlitoFontFamily)
                        }
                    }
                } else {
                    Text(
                        text = "Opcja wyłączona – przy każdym eksporcie aplikacja zapyta, gdzie zapisać plik.",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = CarlitoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupSection(
    settings: AppSettings,
    busy: Boolean,
    onChooseBackupDirectory: () -> Unit,
    onBackupNow: () -> Unit,
    onBackupRegularEnabledChange: (Boolean) -> Unit,
    onBackupIntervalChange: (Int) -> Unit,
    onBackupRetentionChange: (Int) -> Unit,
    onImportBackup: () -> Unit
) {
    val lastBackupFormatter = remember {
        DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.forLanguageTag("pl-PL"))
            .withZone(ZoneId.systemDefault())
    }
    val lastBackupText = if (settings.lastBackupAtMillis > 0L) {
        "Ostatnia kopia zapasowa: " +
            lastBackupFormatter.format(Instant.ofEpochMilli(settings.lastBackupAtMillis))
    } else {
        "Nie utworzono jeszcze żadnej kopii zapasowej."
    }
    val directoryPath = settings.backupDirectory.trim()

    SettingsCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                icon = Icons.Outlined.Backup,
                title = "Kopia zapasowa",
                description = "Kopia zapasowa obejmuje dane wszystkich modułów: Plan miesiąca, Ogłoszenia i Statystykę."
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Miejsce kopii zapasowej",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = CarlitoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = directoryPath.ifEmpty { "Nie wybrano folderu" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = CarlitoFontFamily,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("settings_backup_directory_path")
                        )
                    }
                    OutlinedButton(
                        onClick = onChooseBackupDirectory,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.testTag("settings_backup_directory_button")
                    ) {
                        Text(
                            text = if (directoryPath.isEmpty()) "Wybierz folder…" else "Zmień folder…",
                            fontFamily = CarlitoFontFamily
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBackupNow,
                    enabled = !busy,
                    modifier = Modifier.testTag("settings_backup_now_button")
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Backup,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Stwórz kopię zapasową teraz")
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    enabled = !busy,
                    modifier = Modifier.testTag("settings_backup_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SettingsBackupRestore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Importuj kopię zapasową")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Regularne tworzenie kopii zapasowej",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = CarlitoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Włącz, aby automatycznie tworzyć nowe kopie zapasowe według harmonogramu.",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = CarlitoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = settings.backupRegularEnabled,
                    onCheckedChange = onBackupRegularEnabledChange,
                    modifier = Modifier.testTag("settings_backup_regular_switch")
                )
            }

            val optionsEnabled = settings.backupRegularEnabled

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Częstotliwość automatycznego tworzenia nowej kopii zapasowej",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = CarlitoFontFamily,
                    color = if (optionsEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                BackupDropdown(
                    label = "częstotliwość automatycznego tworzenia nowej kopii zapasowej",
                    options = AppSettings.BACKUP_INTERVAL_OPTIONS,
                    selected = settings.backupIntervalDays,
                    optionLabel = AppSettings::backupIntervalLabel,
                    onSelect = onBackupIntervalChange,
                    enabled = optionsEnabled,
                    width = 170.dp,
                    testTag = "settings_backup_interval_selector",
                    optionTagPrefix = "settings_backup_interval_option"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Liczba przechowywanych kopii zapasowych",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = CarlitoFontFamily,
                    color = if (optionsEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                BackupDropdown(
                    label = "liczba przechowywanych kopii zapasowych",
                    options = AppSettings.BACKUP_RETENTION_OPTIONS,
                    selected = settings.backupRetentionCount,
                    optionLabel = AppSettings::backupRetentionLabel,
                    onSelect = onBackupRetentionChange,
                    enabled = optionsEnabled,
                    width = 210.dp,
                    testTag = "settings_backup_retention_selector",
                    optionTagPrefix = "settings_backup_retention_option"
                )
            }

            Text(
                text = lastBackupText,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("settings_backup_last_label")
            )
            if (settings.backupRegularEnabled && settings.backupIntervalDays > 0 && directoryPath.isEmpty()) {
                Text(
                    text = "Wybierz miejsce kopii zapasowej, aby automatyczne kopie zapasowe były tworzone.",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = CarlitoFontFamily,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun BackupDropdown(
    label: String,
    options: List<Int>,
    selected: Int,
    optionLabel: (Int) -> String,
    onSelect: (Int) -> Unit,
    width: Dp,
    testTag: String,
    optionTagPrefix: String,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .width(width)
                .testTag(testTag)
        ) {
            Text(
                text = optionLabel(selected),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = CarlitoFontFamily,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Rozwiń listę: $label",
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(width)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(option),
                            fontFamily = CarlitoFontFamily,
                            fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    leadingIcon = {
                        if (option == selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Wybrane",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Spacer(Modifier.size(18.dp))
                        }
                    },
                    modifier = Modifier.testTag("${optionTagPrefix}_$option")
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            content()
        }
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = CarlitoFontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}
