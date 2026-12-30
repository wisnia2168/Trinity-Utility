package com.trinityutility.core.settings

import com.trinityutility.core.platform.DesktopPlatform
import java.io.File
import java.util.Properties

/** Sposób wyświetlania okna aplikacji zapamiętany między uruchomieniami. */
enum class WindowPlacementMode {
    FLOATING,
    MAXIMIZED
}

/**
 * Zapamiętany stan okna aplikacji.
 *
 * @property x pozioma pozycja lewego górnego rogu okna w dp (null = domyślne położenie systemowe)
 * @property y pionowa pozycja lewego górnego rogu okna w dp (null = domyślne położenie systemowe)
 * @property width szerokość swobodnego (niezmaksymalizowanego) okna w dp
 * @property height wysokość swobodnego (niezmaksymalizowanego) okna w dp
 * @property placement stan okna (zwykłe lub zmaksymalizowane)
 */
data class WindowGeometry(
    val x: Int? = null,
    val y: Int? = null,
    val width: Int = DEFAULT_WIDTH,
    val height: Int = DEFAULT_HEIGHT,
    val placement: WindowPlacementMode = WindowPlacementMode.FLOATING
) {
    companion object {
        const val DEFAULT_WIDTH = 1440
        const val DEFAULT_HEIGHT = 900
        const val MIN_WIDTH = 640
        const val MIN_HEIGHT = 480
    }
}

/** Prostokąt ekranu w jednostkach dp (współrzędne mogą być ujemne na układach wieloekranowych). */
data class ScreenRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

/**
 * Sprawdza, czy okno ma widoczny fragment paska tytułu na którymkolwiek z ekranów.
 * Dzięki temu po odłączeniu monitora okno nie odtworzy się poza widocznym obszarem.
 */
fun WindowGeometry.isPositionVisibleOnScreens(
    screens: List<ScreenRect>,
    minVisibleWidth: Int = 80,
    minVisibleHeight: Int = 32
): Boolean {
    if (screens.isEmpty()) return true
    val left = x ?: return true
    val top = y ?: return true
    // Pasek tytułu to górny pas okna – musi być w wystarczającym stopniu widoczny,
    // żeby dało się go złapać myszką i przeciągnąć z powrotem na ekran.
    val titleBarHeight = minOf(48, height)
    return screens.any { screen ->
        val overlapWidth = minOf(left + width, screen.x + screen.width) - maxOf(left, screen.x)
        val overlapHeight = minOf(top + titleBarHeight, screen.y + screen.height) - maxOf(top, screen.y)
        overlapWidth >= minVisibleWidth && overlapHeight >= minVisibleHeight
    }
}

/**
 * Poprawia zapisane wymiary okna: pilnuje minimalnego rozmiaru, ogranicza go do
 * największego ekranu i zeruje pozycję, jeśli okno znalazłoby się poza ekranami.
 */
fun WindowGeometry.sanitizedForScreens(screens: List<ScreenRect>): WindowGeometry {
    val maxWidth = screens.maxOfOrNull { it.width } ?: WindowGeometry.DEFAULT_WIDTH
    val maxHeight = screens.maxOfOrNull { it.height } ?: WindowGeometry.DEFAULT_HEIGHT
    val safeWidth = width.coerceIn(WindowGeometry.MIN_WIDTH, maxOf(WindowGeometry.MIN_WIDTH, maxWidth))
    val safeHeight = height.coerceIn(WindowGeometry.MIN_HEIGHT, maxOf(WindowGeometry.MIN_HEIGHT, maxHeight))
    val positionVisible = isPositionVisibleOnScreens(screens)
    return copy(
        x = if (positionVisible) x else null,
        y = if (positionVisible) y else null,
        width = safeWidth,
        height = safeHeight
    )
}

/**
 * Magazyn stanu okna w pliku właściwości (`window-state.properties`) w katalogu danych aplikacji.
 */
class WindowGeometryStore(private val file: File) {

    fun load(): WindowGeometry? {
        if (!file.isFile) return null
        return runCatching {
            val props = Properties()
            file.reader(Charsets.UTF_8).use { props.load(it) }
            val width = props.getProperty("width")?.toIntOrNull() ?: return@runCatching null
            val height = props.getProperty("height")?.toIntOrNull() ?: return@runCatching null
            if (width <= 0 || height <= 0) return@runCatching null
            val placement = props.getProperty("placement")
                // Nieznane wartości (np. starsze FULLSCREEN) traktujemy jak zwykłe okno.
                ?.let { raw -> WindowPlacementMode.entries.firstOrNull { it.name == raw } }
                ?: WindowPlacementMode.FLOATING
            WindowGeometry(
                x = props.getProperty("x")?.toIntOrNull(),
                y = props.getProperty("y")?.toIntOrNull(),
                width = width,
                height = height,
                placement = placement
            )
        }.getOrNull()
    }

    fun save(geometry: WindowGeometry) {
        runCatching {
            file.parentFile?.mkdirs()
            val props = Properties()
            props.setProperty("placement", geometry.placement.name)
            geometry.x?.let { props.setProperty("x", it.toString()) }
            geometry.y?.let { props.setProperty("y", it.toString()) }
            props.setProperty("width", geometry.width.toString())
            props.setProperty("height", geometry.height.toString())
            file.writer(Charsets.UTF_8).use { writer ->
                props.store(writer, "Trinity Utility - stan okna aplikacji")
            }
        }
    }
}

/** Wspólny dostęp do zapisu/odczytu stanu okna w katalogu danych aplikacji. */
object WindowGeometryStorage {
    private val store: WindowGeometryStore by lazy {
        WindowGeometryStore(File(DesktopPlatform.appDataDir(), "window-state.properties"))
    }

    fun load(): WindowGeometry? = store.load()

    fun save(geometry: WindowGeometry) = store.save(geometry)
}
