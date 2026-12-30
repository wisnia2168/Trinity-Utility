package com.trinityutility.app

import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.trinityutility.core.settings.ScreenRect
import com.trinityutility.core.settings.WindowGeometry
import com.trinityutility.core.settings.WindowGeometryStorage
import com.trinityutility.core.settings.WindowPlacementMode
import com.trinityutility.core.settings.sanitizedForScreens
import java.awt.GraphicsEnvironment
import java.awt.Window
import java.awt.Rectangle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Swobodne (niezmaksymalizowane) granice okna w dp – zapamiętywane także przy oknie zmaksymalizowanym. */
internal data class FloatingWindowBounds(
    val x: Int?,
    val y: Int?,
    val width: Int,
    val height: Int
)

/**
 * Wczytuje zapisany stan okna i koryguje go względem aktualnie podłączonych ekranów,
 * żeby okno nie odtworzyło się poza widocznym obszarem (np. po odłączeniu monitora).
 */
internal fun loadInitialWindowGeometry(): WindowGeometry? {
    val saved = WindowGeometryStorage.load() ?: return null
    val screens = runCatching {
        val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
        env.screenDevices.mapNotNull { device ->
            val config = device.defaultConfiguration ?: return@mapNotNull null
            val bounds = config.bounds
            if (bounds.width <= 0 || bounds.height <= 0) return@mapNotNull null
            val scale = config.defaultTransform.scaleX.takeIf { it > 0.0 } ?: 1.0
            ScreenRect(
                x = (bounds.x / scale).roundToInt(),
                y = (bounds.y / scale).roundToInt(),
                width = (bounds.width / scale).roundToInt(),
                height = (bounds.height / scale).roundToInt()
            )
        }
    }.getOrDefault(emptyList())
    return saved.sanitizedForScreens(screens)
}

/**
 * Czeka, aż okno zostanie pokazane, a menedżer okien ustali rzeczywiste obramowanie
 * (na X11 pierwsze insety AWT bywają zastępcze, zanim przyjdzie _NET_FRAME_EXTENTS).
 * Stosowanie zapisanych granic przed ustabilizowaniem insetów przesuwałoby rozmiar okna
 * przy każdym uruchomieniu (AWT odejmowałby błędne insety od zapisanego rozmiaru).
 */
internal suspend fun awaitWindowInsetsSettled(window: Window, maxWaitMs: Long = 120) {
    while (!window.isShowing) delay(10)
    val initial = window.insets
    var last = initial
    var lastChangeNanos = System.nanoTime()
    val deadline = lastChangeNanos + maxWaitMs * 1_000_000L
    while (System.nanoTime() < deadline) {
        delay(8)
        val current = window.insets
        val now = System.nanoTime()
        if (current != last) {
            last = current
            lastChangeNanos = now
        } else if (last != initial && now - lastChangeNanos >= 16_000_000L) {
            break
        }
    }
}

internal fun WindowPlacementMode.toComposePlacement(): WindowPlacement = when (this) {
    WindowPlacementMode.FLOATING -> WindowPlacement.Floating
    WindowPlacementMode.MAXIMIZED -> WindowPlacement.Maximized
}

/**
 * Buduje aktualny stan okna do zapisu. Gdy okno jest zmaksymalizowane, zachowuje
 * ostatnie znane swobodne położenie i rozmiar (żeby po przywróceniu okna wróciło ono
 * do rozsądnych wymiarów, a nie do rozmiaru ekranu). Dla zwykłego okna preferuje
 * bieżące granice ramy okna (AWT), żeby zapis nie gubił ostatniego ruchu/zmiany rozmiaru.
 */
internal fun WindowState.currentGeometry(
    lastFloating: FloatingWindowBounds,
    currentBounds: Rectangle? = null
): WindowGeometry {
    val mode = when (placement) {
        WindowPlacement.Maximized -> WindowPlacementMode.MAXIMIZED
        WindowPlacement.Floating, WindowPlacement.Fullscreen -> WindowPlacementMode.FLOATING
    }
    val floating = if (placement == WindowPlacement.Floating && !isMinimized) {
        if (currentBounds != null && currentBounds.width > 0 && currentBounds.height > 0) {
            FloatingWindowBounds(
                x = currentBounds.x,
                y = currentBounds.y,
                width = currentBounds.width,
                height = currentBounds.height
            )
        } else {
            val currentSize = size
            val width = currentSize.width.value.roundToInt()
            val height = currentSize.height.value.roundToInt()
            if (width > 0 && height > 0) {
                val currentPosition = position
                FloatingWindowBounds(
                    x = (currentPosition as? WindowPosition.Absolute)?.x?.value?.roundToInt() ?: lastFloating.x,
                    y = (currentPosition as? WindowPosition.Absolute)?.y?.value?.roundToInt() ?: lastFloating.y,
                    width = width,
                    height = height
                )
            } else {
                lastFloating
            }
        }
    } else {
        lastFloating
    }
    return WindowGeometry(
        x = floating.x,
        y = floating.y,
        width = floating.width,
        height = floating.height,
        placement = mode
    )
}
