package com.trinityutility.core.settings

import com.trinityutility.core.platform.DesktopPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Properties

/**
 * Ustawienia aplikacji współdzielone przez wszystkie moduły.
 *
 * @property scalePercent skalowanie całego interfejsu (100..250 co 25)
 * @property useDefaultSaveDirectory czy pliki generowane przez aplikację mają trafiać
 *   od razu do [defaultSaveDirectory] bez pytania użytkownika o lokalizację
 * @property defaultSaveDirectory ścieżka katalogu domyślnego zapisu (pusta, gdy nie wybrano)
 * @property backupDirectory katalog, w którym zapisywane są kopie zapasowe danych modułów
 * @property backupRegularEnabled czy regularne (automatyczne) kopie zapasowe są włączone
 * @property backupIntervalDays częstotliwość automatycznych kopii w dniach (`0` = nigdy)
 * @property backupRetentionCount liczba ostatnich kopii zapasowych do przechowania (1..4)
 * @property lastBackupAtMillis znacznik czasu ostatnio utworzonej kopii zapasowej
 */
data class AppSettings(
    val scalePercent: Int = 100,
    val useDefaultSaveDirectory: Boolean = false,
    val defaultSaveDirectory: String = "",
    val backupDirectory: String = "",
    val backupRegularEnabled: Boolean = false,
    val backupIntervalDays: Int = 0,
    val backupRetentionCount: Int = 3,
    val lastBackupAtMillis: Long = 0L
) {
    companion object {
        /** Dostępne wartości skalowania interfejsu (procent). */
        val SCALE_OPTIONS: List<Int> = (100..250 step 25).toList()

        /** Dostępne częstotliwości automatycznych kopii zapasowych (dni, 0 = nigdy). */
        val BACKUP_INTERVAL_OPTIONS: List<Int> = listOf(0, 1, 3, 7, 14, 30)

        /** Dostępne wartości liczby przechowywanych ostatnich kopii zapasowych. */
        val BACKUP_RETENTION_OPTIONS: List<Int> = listOf(1, 2, 3, 4)

        /** Etykieta częstotliwości kopii zapasowej. */
        fun backupIntervalLabel(days: Int): String = when (days) {
            0 -> "nigdy"
            1 -> "1 dzień"
            3 -> "3 dni"
            7 -> "1 tydzień"
            14 -> "2 tygodnie"
            30 -> "miesiąc"
            else -> "$days dni"
        }

        /** Etykieta liczby przechowywanych kopii zapasowych. */
        fun backupRetentionLabel(count: Int): String = when (count) {
            1 -> "1 ostatnia kopia"
            else -> "$count ostatnie kopie"
        }

        /** Ogranicza częstotliwość kopii do dostępnych opcji. */
        fun sanitizeBackupInterval(days: Int): Int =
            if (days in BACKUP_INTERVAL_OPTIONS) days else 0

        /** Ogranicza liczbę przechowywanych kopii do 1..4. */
        fun sanitizeBackupRetention(count: Int): Int =
            if (count in BACKUP_RETENTION_OPTIONS) count else 3

        /** Zaokrągla wartość do najbliższej dostępnej opcji (z ograniczeniem do 100–250%). */
        fun sanitizeScale(percent: Int): Int {
            if (percent in SCALE_OPTIONS) return percent
            val clamped = percent.coerceIn(SCALE_OPTIONS.first(), SCALE_OPTIONS.last())
            val steps = (clamped - SCALE_OPTIONS.first() + 12) / 25
            return (SCALE_OPTIONS.first() + steps * 25).coerceIn(SCALE_OPTIONS.first(), SCALE_OPTIONS.last())
        }
    }
}

/** Rozwiązuje docelowy plik przy włączonym domyślnym miejscu zapisu (lub null, gdy nieaktywne). */
fun resolveDefaultSaveTarget(
    settings: AppSettings,
    suggestedName: String,
    extension: String? = null
): File? {
    if (!settings.useDefaultSaveDirectory) return null
    val dir = settings.defaultSaveDirectory.takeIf { it.isNotBlank() }?.let(::File) ?: return null
    if (!dir.isDirectory) return null
    return File(dir, ensureExtension(suggestedName, extension))
}

/** Dodaje rozszerzenie, jeśli nazwa pliku jeszcze go nie ma. */
fun ensureExtension(fileName: String, extension: String?): String {
    val ext = extension?.trim()?.trimStart('.')?.takeIf { it.isNotEmpty() } ?: return fileName
    return if (fileName.endsWith(".$ext", ignoreCase = true)) fileName else "$fileName.$ext"
}

/**
 * Trwały magazyn ustawień w pliku `settings.properties` w katalogu danych aplikacji.
 * Udostępnia reaktywny [settings] dla UI oraz synchroniczny [current] dla warstwy zapisu plików.
 */
object AppSettingsStore {
    private val settingsFile: File by lazy {
        File(DesktopPlatform.appDataDir(), "settings.properties")
    }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun current(): AppSettings = _settings.value

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value).let { sanitized ->
            sanitized.copy(
                scalePercent = AppSettings.sanitizeScale(sanitized.scalePercent),
                defaultSaveDirectory = sanitized.defaultSaveDirectory.trim(),
                backupDirectory = sanitized.backupDirectory.trim(),
                backupRegularEnabled = sanitized.backupRegularEnabled,
                backupIntervalDays = AppSettings.sanitizeBackupInterval(sanitized.backupIntervalDays),
                backupRetentionCount = AppSettings.sanitizeBackupRetention(sanitized.backupRetentionCount),
                lastBackupAtMillis = sanitized.lastBackupAtMillis.coerceAtLeast(0L)
            )
        }
        if (next == _settings.value) return
        _settings.value = next
        persist(next)
    }

    fun setScalePercent(percent: Int) {
        update { it.copy(scalePercent = AppSettings.sanitizeScale(percent)) }
    }

    fun setDefaultSaveDirectory(enabled: Boolean, directory: String? = null) {
        update { current ->
            val target = directory?.trim().orEmpty().ifEmpty { current.defaultSaveDirectory }
            current.copy(
                useDefaultSaveDirectory = enabled,
                defaultSaveDirectory = target
            )
        }
    }

    fun setBackupDirectory(directory: String) {
        update { it.copy(backupDirectory = directory) }
    }

    fun setBackupRegularEnabled(enabled: Boolean) {
        update { it.copy(backupRegularEnabled = enabled) }
    }

    fun setBackupIntervalDays(days: Int) {
        update { it.copy(backupIntervalDays = days) }
    }

    fun setBackupRetentionCount(count: Int) {
        update { it.copy(backupRetentionCount = count) }
    }

    fun setLastBackupAt(millis: Long) {
        update { it.copy(lastBackupAtMillis = millis) }
    }

    private fun load(): AppSettings {
        val defaults = AppSettings()
        val file = settingsFile
        if (!file.isFile) return defaults
        return runCatching {
            val props = Properties()
            file.reader(Charsets.UTF_8).use { props.load(it) }
            val rawInterval = props.getProperty("backupIntervalDays")?.toIntOrNull() ?: defaults.backupIntervalDays
            AppSettings(
                scalePercent = AppSettings.sanitizeScale(
                    props.getProperty("scalePercent")?.toIntOrNull() ?: defaults.scalePercent
                ),
                useDefaultSaveDirectory = props.getProperty("useDefaultSaveDirectory")
                    ?.toBooleanStrictOrNull() ?: defaults.useDefaultSaveDirectory,
                defaultSaveDirectory = props.getProperty("defaultSaveDirectory").orEmpty(),
                backupDirectory = props.getProperty("backupDirectory").orEmpty(),
                backupRegularEnabled = props.getProperty("backupRegularEnabled")?.toBooleanStrictOrNull()
                    ?: (rawInterval > 0),
                backupIntervalDays = AppSettings.sanitizeBackupInterval(rawInterval),
                backupRetentionCount = AppSettings.sanitizeBackupRetention(
                    props.getProperty("backupRetentionCount")?.toIntOrNull() ?: defaults.backupRetentionCount
                ),
                lastBackupAtMillis = (props.getProperty("lastBackupAtMillis")?.toLongOrNull() ?: 0L)
                    .coerceAtLeast(0L)
            )
        }.getOrDefault(defaults)
    }

    private fun persist(settings: AppSettings) {
        runCatching {
            settingsFile.parentFile?.mkdirs()
            val props = Properties()
            props.setProperty("scalePercent", settings.scalePercent.toString())
            props.setProperty("useDefaultSaveDirectory", settings.useDefaultSaveDirectory.toString())
            props.setProperty("defaultSaveDirectory", settings.defaultSaveDirectory)
            props.setProperty("backupDirectory", settings.backupDirectory)
            props.setProperty("backupRegularEnabled", settings.backupRegularEnabled.toString())
            props.setProperty("backupIntervalDays", settings.backupIntervalDays.toString())
            props.setProperty("backupRetentionCount", settings.backupRetentionCount.toString())
            props.setProperty("lastBackupAtMillis", settings.lastBackupAtMillis.toString())
            settingsFile.writer(Charsets.UTF_8).use { writer ->
                props.store(writer, "Trinity Utility - ustawienia aplikacji")
            }
        }
    }
}
