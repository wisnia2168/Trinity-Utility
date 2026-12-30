package com.trinityutility.core.platform

import com.trinityutility.core.settings.AppSettingsStore
import com.trinityutility.core.settings.ensureExtension
import com.trinityutility.core.settings.resolveDefaultSaveTarget
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.io.File
import java.net.URI
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.Timer
import javax.swing.UIManager

/**
 * Desktopowe odpowiedniki funkcji, które na Androidzie realizowały ActivityResult,
 * Intent.ACTION_SEND, przeglądarka WebView oraz katalog cache/plików aplikacji.
 *
 * Okna wyboru plików i katalogów korzystają z systemowych menedżerów plików:
 * na KDE (Plasma) z natywnego okna KDE (`kdialog`, wygląd i miejsca jak w Dolphinie),
 * na pozostałych pulpitach Linuksa z `zenity` (okno GTK), a gdy ich nie ma –
 * z awtowego okna systemowego. Na macOS i Windows używane są natywne okna systemu.
 */
object DesktopPlatform {

    internal enum class LinuxDialogBackend { KDIALOG, ZENITY }

    private data class DialogResult(val exitCode: Int, val stdout: String)

    private val EXTRA_EXECUTABLE_DIRS = listOf("/usr/bin", "/usr/local/bin", "/bin", "/snap/bin")

    fun appDataDir(): File {
        val override = System.getenv("TRINITY_UTILITY_DATA_DIR")?.trim().orEmpty()
        val dir = if (override.isNotEmpty()) {
            File(override)
        } else {
            val home = File(System.getProperty("user.home"))
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            when {
                os.contains("win") -> {
                    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                    File(appData ?: File(home, "AppData/Roaming").path, "Trinity Utility")
                }
                os.contains("mac") || os.contains("darwin") ->
                    File(home, "Library/Application Support/Trinity Utility")
                else -> {
                    val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                    File(xdg ?: File(home, ".local/share").path, "trinity-utility")
                }
            }
        }
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun cacheDir(): File {
        val dir = File(appDataDir(), "cache")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Zapis pliku: przy włączonym „Domyślnym miejscu zapisu plików” zwraca od razu ścieżkę
     * w wybranym katalogu (bez okna dialogowego), w przeciwnym razie otwiera systemowe okno
     * „Zapisz jako”. Zwraca wybrany plik lub null po anulowaniu.
     */
    fun saveFile(
        title: String,
        suggestedName: String,
        extension: String? = null
    ): File? {
        val settings = AppSettingsStore.current()
        resolveDefaultSaveTarget(settings, suggestedName, extension)?.let { return it }

        val safeName = suggestedName.ifBlank { "plik" }
        val initialDirectory = settings.defaultSaveDirectory
            .takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf { it.isDirectory }
        val extensions = listOfNotNull(extension)

        val target = when (linuxDialogBackend()) {
            LinuxDialogBackend.KDIALOG -> saveFileWithKdialog(title, safeName, initialDirectory, extensions)
            LinuxDialogBackend.ZENITY -> saveFileWithZenity(title, safeName, initialDirectory, extensions)
            null -> saveFileWithAwtDialog(title, safeName, initialDirectory)
        } ?: return null
        return File(ensureExtension(target.absolutePath, extension))
    }

    /**
     * Wybór katalogu (np. domyślnego miejsca zapisu plików) przez okno systemowego
     * menedżera plików (na KDE – natywne okno KDE/Dolphin, dalej zenity lub awtowe).
     */
    fun chooseDirectory(
        title: String,
        initialDirectory: String? = null
    ): File? {
        val startDir = initialDirectory
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let(::File)
            ?.takeIf { it.isDirectory }
            ?: defaultStartDirectory()

        return when (linuxDialogBackend()) {
            LinuxDialogBackend.KDIALOG -> chooseDirectoryWithKdialog(title, startDir)
            LinuxDialogBackend.ZENITY -> chooseDirectoryWithZenity(title, startDir)
            null -> chooseDirectoryWithAwtDialog(title, startDir)
        }
    }

    /** Odczyt pliku (np. import JSON) przez systemowe okno „Otwórz”. */
    fun openFile(
        title: String,
        extensions: List<String> = emptyList()
    ): File? {
        val startDir = defaultStartDirectory()
        return when (linuxDialogBackend()) {
            LinuxDialogBackend.KDIALOG -> openFileWithKdialog(title, startDir, extensions)
            LinuxDialogBackend.ZENITY -> openFileWithZenity(title, startDir, extensions)
            null -> openFileWithAwtDialog(title, extensions)
        }
    }

    /** Otwiera adres w domyślnej przeglądarce systemowej. */
    fun openInBrowser(url: String): Boolean = runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
            true
        } else {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            val command = when {
                os.contains("win") -> listOf("rundll32", "url.dll,FileProtocolHandler", url)
                os.contains("mac") || os.contains("darwin") -> listOf("open", url)
                else -> listOf("xdg-open", url)
            }
            ProcessBuilder(command).start()
            true
        }
    }.getOrDefault(false)

    /** Otwiera plik (np. PDF) w domyślnej aplikacji systemowej. */
    fun openFileExternally(file: File): Boolean = runCatching {
        if (!file.exists()) return false
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(file)
            true
        } else {
            val os = System.getProperty("os.name").lowercase(Locale.ROOT)
            val command = when {
                os.contains("win") -> listOf("cmd", "/c", "start", "", file.absolutePath)
                os.contains("mac") || os.contains("darwin") -> listOf("open", file.absolutePath)
                else -> listOf("xdg-open", file.absolutePath)
            }
            ProcessBuilder(command).start()
            true
        }
    }.getOrDefault(false)

    // ---------------------------------------------------------------------
    // Wybór backendu okien systemowych
    // ---------------------------------------------------------------------

    private fun isLinux(): Boolean =
        System.getProperty("os.name", "").lowercase(Locale.ROOT).contains("linux")

    private fun isMac(): Boolean =
        System.getProperty("os.name", "").lowercase(Locale.ROOT).let { it.contains("mac") || it.contains("darwin") }

    internal fun isKdeDesktop(env: (String) -> String?): Boolean {
        val desktop = env("XDG_CURRENT_DESKTOP").orEmpty()
        if (desktop.split(':').any { it.trim().equals("KDE", ignoreCase = true) }) return true
        if (env("KDE_FULL_SESSION").equals("true", ignoreCase = true)) return true
        val session = env("DESKTOP_SESSION").orEmpty()
        return session.contains("plasma", ignoreCase = true) || session.contains("kde", ignoreCase = true)
    }

    internal fun selectLinuxDialogBackend(
        linux: Boolean,
        kde: Boolean,
        executable: (String) -> String?
    ): LinuxDialogBackend? {
        if (!linux) return null
        if (kde && executable("kdialog") != null) return LinuxDialogBackend.KDIALOG
        if (executable("zenity") != null) return LinuxDialogBackend.ZENITY
        if (executable("kdialog") != null) return LinuxDialogBackend.KDIALOG
        return null
    }

    private fun linuxDialogBackend(): LinuxDialogBackend? = selectLinuxDialogBackend(
        linux = isLinux(),
        kde = isKdeDesktop(System::getenv),
        executable = ::findExecutable
    )

    internal fun findExecutableIn(dirs: List<String>, name: String): String? =
        dirs.asSequence()
            .filter { it.isNotBlank() }
            .map { File(it, name) }
            .firstOrNull { it.isFile && it.canExecute() }
            ?.absolutePath

    private fun findExecutable(name: String): String? {
        val pathDirs = System.getenv("PATH").orEmpty().split(File.pathSeparator)
        return findExecutableIn(pathDirs + EXTRA_EXECUTABLE_DIRS, name)
    }

    private fun defaultStartDirectory(): File {
        val home = System.getProperty("user.home").orEmpty().takeIf { it.isNotBlank() }?.let(::File)
        return home?.takeIf { it.isDirectory } ?: File(".")
    }

    // ---------------------------------------------------------------------
    // KDE – natywne okna systemowe (kdialog; okna KDE jak w Dolphinie)
    // ---------------------------------------------------------------------

    private fun chooseDirectoryWithKdialog(title: String, startDir: File?): File? {
        val exe = findExecutable("kdialog") ?: return null
        val result = runDialogCommand(buildKdialogDirectoryCommand(exe, title, startDir)) ?: return null
        return selectedPath(result)?.let(::File)?.takeIf { it.isDirectory }
    }

    private fun saveFileWithKdialog(
        title: String,
        suggestedName: String,
        initialDirectory: File?,
        extensions: List<String>
    ): File? {
        val exe = findExecutable("kdialog") ?: return null
        val startDir = initialDirectory ?: defaultStartDirectory()
        val startPath = File(startDir, suggestedName).absolutePath
        val result = runDialogCommand(buildKdialogSaveCommand(exe, title, startPath, extensions)) ?: return null
        return selectedPath(result)?.let(::File)
    }

    private fun openFileWithKdialog(title: String, startDir: File?, extensions: List<String>): File? {
        val exe = findExecutable("kdialog") ?: return null
        val result = runDialogCommand(buildKdialogOpenCommand(exe, title, startDir?.absolutePath, extensions)) ?: return null
        return selectedPath(result)?.let(::File)?.takeIf { it.isFile }
    }

    internal fun buildKdialogDirectoryCommand(executable: String, title: String, startDir: File?): List<String> = buildList {
        add(executable)
        add("--getexistingdirectory")
        if (startDir != null) add(startDir.absolutePath)
        add("--title")
        add(title)
    }

    internal fun buildKdialogSaveCommand(
        executable: String,
        title: String,
        startPath: String,
        extensions: List<String>
    ): List<String> = buildList {
        add(executable)
        add("--getsavefilename")
        add(startPath)
        kdialogFilter(extensions)?.let(::add)
        add("--title")
        add(title)
    }

    internal fun buildKdialogOpenCommand(
        executable: String,
        title: String,
        startDir: String?,
        extensions: List<String>
    ): List<String> = buildList {
        add(executable)
        add("--getopenfilename")
        if (!startDir.isNullOrBlank()) add(startDir)
        kdialogFilter(extensions)?.let(::add)
        add("--title")
        add(title)
    }

    internal fun kdialogFilter(extensions: List<String>): String? {
        val exts = normalizedExtensions(extensions)
        if (exts.isEmpty()) return null
        val patterns = exts
            .flatMap { listOf("*.${it.lowercase(Locale.ROOT)}", "*.${it.uppercase(Locale.ROOT)}") }
            .distinct()
            .joinToString(" ")
        return "${filesLabel(exts)} ($patterns)"
    }

    // ---------------------------------------------------------------------
    // GTK – zenity (fallback na pulpitach bez kdialog, np. GNOME/XFCE)
    // ---------------------------------------------------------------------

    private fun chooseDirectoryWithZenity(title: String, startDir: File?): File? {
        val exe = findExecutable("zenity") ?: return null
        val result = runDialogCommand(buildZenityDirectoryCommand(exe, title, startDir)) ?: return null
        return selectedPath(result)?.let(::File)?.takeIf { it.isDirectory }
    }

    private fun saveFileWithZenity(
        title: String,
        suggestedName: String,
        initialDirectory: File?,
        extensions: List<String>
    ): File? {
        val exe = findExecutable("zenity") ?: return null
        val startDir = initialDirectory ?: defaultStartDirectory()
        val result = runDialogCommand(
            buildZenitySaveCommand(exe, title, File(startDir, suggestedName), extensions)
        ) ?: return null
        return selectedPath(result)?.let(::File)
    }

    private fun openFileWithZenity(title: String, startDir: File?, extensions: List<String>): File? {
        val exe = findExecutable("zenity") ?: return null
        val result = runDialogCommand(buildZenityOpenCommand(exe, title, startDir, extensions)) ?: return null
        return selectedPath(result)?.let(::File)?.takeIf { it.isFile }
    }

    internal fun buildZenityDirectoryCommand(executable: String, title: String, startDir: File?): List<String> = buildList {
        add(executable)
        add("--file-selection")
        add("--directory")
        add("--modal")
        add("--title=$title")
        startDir?.let { add("--filename=${directoryPrefix(it)}") }
    }

    internal fun buildZenitySaveCommand(
        executable: String,
        title: String,
        suggestedFile: File,
        extensions: List<String>
    ): List<String> = buildList {
        add(executable)
        add("--file-selection")
        add("--save")
        add("--confirm-overwrite")
        add("--modal")
        add("--title=$title")
        add("--filename=${suggestedFile.absolutePath}")
        zenityFileFilter(extensions)?.let { add("--file-filter=$it") }
    }

    internal fun buildZenityOpenCommand(
        executable: String,
        title: String,
        startDir: File?,
        extensions: List<String>
    ): List<String> = buildList {
        add(executable)
        add("--file-selection")
        add("--modal")
        add("--title=$title")
        startDir?.let { add("--filename=${directoryPrefix(it)}") }
        zenityFileFilter(extensions)?.let { add("--file-filter=$it") }
    }

    private fun directoryPrefix(dir: File): String {
        val path = dir.absolutePath
        return if (path.endsWith(File.separator)) path else path + File.separator
    }

    internal fun zenityFileFilter(extensions: List<String>): String? {
        val exts = normalizedExtensions(extensions)
        if (exts.isEmpty()) return null
        val patterns = exts
            .flatMap { listOf("*.${it.lowercase(Locale.ROOT)}", "*.${it.uppercase(Locale.ROOT)}") }
            .distinct()
            .joinToString(" ")
        return "${filesLabel(exts)} | $patterns"
    }

    private fun normalizedExtensions(extensions: List<String>): List<String> =
        extensions.map { it.trim().trimStart('.').lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun filesLabel(exts: List<String>): String =
        if (exts.size == 1) {
            "Pliki ${exts.first().uppercase(Locale.ROOT)}"
        } else {
            "Pliki (${exts.joinToString(", ") { it.uppercase(Locale.ROOT) }})"
        }

    // ---------------------------------------------------------------------
    // Fallback: AWT/Swing (macOS, Windows, Linux bez kdialog/zenity)
    // ---------------------------------------------------------------------

    private fun saveFileWithAwtDialog(
        title: String,
        suggestedName: String,
        initialDirectory: File?
    ): File? {
        val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
        dialog.file = suggestedName
        initialDirectory?.let { dialog.directory = it.absolutePath }
        dialog.isVisible = true
        val fileName = dialog.file ?: return null
        val dir = dialog.directory ?: return null
        return File(dir, fileName)
    }

    private fun openFileWithAwtDialog(title: String, extensions: List<String>): File? {
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
        if (extensions.isNotEmpty()) {
            dialog.setFilenameFilter { _, name ->
                val lower = name.lowercase(Locale.ROOT)
                extensions.any { lower.endsWith(".${it.trim().trimStart('.').lowercase(Locale.ROOT)}") }
            }
        }
        dialog.isVisible = true
        val fileName = dialog.file ?: return null
        val dir = dialog.directory ?: return null
        return File(dir, fileName)
    }

    private fun chooseDirectoryWithAwtDialog(title: String, startDir: File?): File? {
        if (isMac()) return chooseDirectoryWithMacFileDialog(title, startDir)
        return runCatching {
            runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
            val chooser = JFileChooser().apply {
                dialogTitle = title
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                isAcceptAllFileFilterUsed = false
                isMultiSelectionEnabled = false
                startDir?.takeIf { it.isDirectory }?.let { currentDirectory = it }
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile?.takeIf { it.isDirectory }
            } else {
                null
            }
        }.getOrNull()
    }

    /** macOS: natywne okno wyboru folderu przez NSOpenPanel w trybie katalogów. */
    private fun chooseDirectoryWithMacFileDialog(title: String, startDir: File?): File? {
        val key = "apple.awt.fileDialogForDirectories"
        val previous = System.getProperty(key)
        System.setProperty(key, "true")
        try {
            val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
            startDir?.let { dialog.directory = it.absolutePath }
            dialog.isVisible = true
            val name = dialog.file ?: return null
            val dir = dialog.directory ?: return null
            return File(dir, name).takeIf { it.isDirectory }
        } finally {
            if (previous == null) System.clearProperty(key) else System.setProperty(key, previous)
        }
    }

    // ---------------------------------------------------------------------
    // Uruchamianie systemowego okna (osobny proces) bez zamrażania interfejsu
    // ---------------------------------------------------------------------

    private fun selectedPath(result: DialogResult): String? =
        if (result.exitCode == 0) result.stdout.trim().takeIf { it.isNotEmpty() } else null

    /**
     * Uruchamia systemowe okno wyboru (kdialog/zenity) i czeka na wynik.
     * Oczekiwanie odbywa się w pętli wtórnej AWT, więc okno aplikacji nadal
     * przetwarza zdarzenia i odświeża się, dopóki użytkownik nie zamknie okna systemowego.
     */
    private fun runDialogCommand(command: List<String>): DialogResult? {
        val process = runCatching {
            ProcessBuilder(command)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
        }.getOrNull() ?: return null
        runCatching { process.outputStream.close() }

        val output = StringBuilder()
        val reader = Thread({
            runCatching {
                process.inputStream.bufferedReader(Charsets.UTF_8).use { stream ->
                    val text = stream.readText()
                    synchronized(output) { output.append(text) }
                }
            }
        }, "trinity-file-dialog-output").apply {
            isDaemon = true
            start()
        }

        waitForProcess(process)
        runCatching { reader.join(1000) }
        val exitCode = runCatching { process.exitValue() }.getOrDefault(-1)
        val text = synchronized(output) { output.toString() }
        return DialogResult(exitCode, text)
    }

    private fun waitForProcess(process: Process) {
        if (!EventQueue.isDispatchThread()) {
            runCatching { process.waitFor() }
            return
        }
        val loop = runCatching {
            Toolkit.getDefaultToolkit().systemEventQueue.createSecondaryLoop()
        }.getOrNull()
        if (loop == null) {
            runCatching { process.waitFor() }
            return
        }
        val timer = Timer(30) { if (!process.isAlive) loop.exit() }
        timer.start()
        try {
            if (process.isAlive) loop.enter()
        } finally {
            timer.stop()
        }
        runCatching { process.waitFor() }
    }
}
