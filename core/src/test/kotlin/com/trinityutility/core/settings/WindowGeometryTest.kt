package com.trinityutility.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WindowGeometryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun storeRoundTripsFloatingGeometry() {
        val file = tempFolder.newFile("window-state.properties")
        val store = WindowGeometryStore(file)
        val geometry = WindowGeometry(x = 120, y = 80, width = 1280, height = 760)

        store.save(geometry)

        assertEquals(geometry, store.load())
    }

    @Test
    fun storeRoundTripsMaximizedPlacementAndMissingPosition() {
        val file = tempFolder.newFile("window-state.properties")
        val store = WindowGeometryStore(file)
        val geometry = WindowGeometry(
            x = null,
            y = null,
            width = 1000,
            height = 700,
            placement = WindowPlacementMode.MAXIMIZED
        )

        store.save(geometry)

        assertEquals(geometry, store.load())
    }

    @Test
    fun storeFallsBackToFloatingForUnknownPlacement() {
        val file = tempFolder.newFile("window-state.properties")
        file.writeText("placement=FULLSCREEN\nwidth=1100\nheight=700\nx=10\ny=20\n")
        val loaded = WindowGeometryStore(file).load()
        assertNotNull(loaded)
        assertEquals(WindowPlacementMode.FLOATING, loaded!!.placement)
        assertEquals(1100, loaded.width)
        assertEquals(700, loaded.height)
    }

    @Test
    fun storeReturnsNullWhenFileMissingOrCorrupted() {
        val missing = WindowGeometryStore(tempFolder.newFile("missing.properties").apply { delete() })
        assertNull(missing.load())

        val corrupted = tempFolder.newFile("corrupted.properties")
        corrupted.writeText("width=abc\nheight=-5\n")
        assertNull(WindowGeometryStore(corrupted).load())
    }

    @Test
    fun geometryOffAllScreensResetsPositionButKeepsSize() {
        val screens = listOf(ScreenRect(0, 0, 1920, 1080))
        val saved = WindowGeometry(x = 3000, y = 100, width = 1200, height = 800)

        val sanitized = saved.sanitizedForScreens(screens)

        assertNull(sanitized.x)
        assertNull(sanitized.y)
        assertEquals(1200, sanitized.width)
        assertEquals(800, sanitized.height)
        assertTrue(sanitized.copy(x = 100, y = 100).isPositionVisibleOnScreens(screens))
    }

    @Test
    fun geometryPartiallyOffScreenButTitleBarReachableStaysOnScreen() {
        val screens = listOf(ScreenRect(0, 0, 1920, 1080))
        val saved = WindowGeometry(x = 1700, y = 950, width = 1000, height = 700)

        val sanitized = saved.sanitizedForScreens(screens)

        assertEquals(1700, sanitized.x)
        assertEquals(950, sanitized.y)
    }

    @Test
    fun geometryWithTitleBarAboveScreenIsReset() {
        val screens = listOf(ScreenRect(0, 0, 1920, 1080))
        val saved = WindowGeometry(x = 200, y = -300, width = 1200, height = 800)

        assertFalse(saved.isPositionVisibleOnScreens(screens))
        val sanitized = saved.sanitizedForScreens(screens)
        assertNull(sanitized.x)
        assertNull(sanitized.y)
    }

    @Test
    fun geometryIsClampedToScreenAndMinimumSize() {
        val screens = listOf(ScreenRect(0, 0, 1600, 900))
        val tooBig = WindowGeometry(x = 100, y = 100, width = 4000, height = 3000)
        val tooSmall = WindowGeometry(x = 100, y = 100, width = 100, height = 50)

        val big = tooBig.sanitizedForScreens(screens)
        assertEquals(1600, big.width)
        assertEquals(900, big.height)

        val small = tooSmall.sanitizedForScreens(screens)
        assertEquals(WindowGeometry.MIN_WIDTH, small.width)
        assertEquals(WindowGeometry.MIN_HEIGHT, small.height)
    }

    @Test
    fun geometryOnSecondaryScreenIsAccepted() {
        val screens = listOf(
            ScreenRect(0, 0, 1920, 1080),
            ScreenRect(1920, 0, 2560, 1440)
        )
        val saved = WindowGeometry(x = 2100, y = 120, width = 1400, height = 900)

        assertTrue(saved.isPositionVisibleOnScreens(screens))
        assertNotNull(saved.sanitizedForScreens(screens).x)
        assertEquals(2100, saved.sanitizedForScreens(screens).x)
    }
}
