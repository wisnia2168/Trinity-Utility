package com.trinityutility.core.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DesktopPlatformTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun detectsKdeDesktopFromEnvironment() {
        assertTrue(DesktopPlatform.isKdeDesktop { if (it == "XDG_CURRENT_DESKTOP") "KDE" else null })
        assertTrue(DesktopPlatform.isKdeDesktop { if (it == "XDG_CURRENT_DESKTOP") "ubuntu:KDE" else null })
        assertTrue(DesktopPlatform.isKdeDesktop { if (it == "KDE_FULL_SESSION") "true" else null })
        assertTrue(DesktopPlatform.isKdeDesktop { if (it == "DESKTOP_SESSION") "plasma" else null })
        assertFalse(DesktopPlatform.isKdeDesktop { if (it == "XDG_CURRENT_DESKTOP") "ubuntu:GNOME" else null })
        assertFalse(DesktopPlatform.isKdeDesktop { null })
    }

    @Test
    fun selectsSystemDialogBackendForLinuxDesktops() {
        fun tools(vararg names: String): (String) -> String? =
            { name -> name.takeIf { it in names }?.let { "/usr/bin/$it" } }

        assertEquals(
            DesktopPlatform.LinuxDialogBackend.KDIALOG,
            DesktopPlatform.selectLinuxDialogBackend(linux = true, kde = true, executable = tools("kdialog", "zenity"))
        )
        assertEquals(
            DesktopPlatform.LinuxDialogBackend.ZENITY,
            DesktopPlatform.selectLinuxDialogBackend(linux = true, kde = true, executable = tools("zenity"))
        )
        assertEquals(
            DesktopPlatform.LinuxDialogBackend.ZENITY,
            DesktopPlatform.selectLinuxDialogBackend(linux = true, kde = false, executable = tools("kdialog", "zenity"))
        )
        assertEquals(
            DesktopPlatform.LinuxDialogBackend.KDIALOG,
            DesktopPlatform.selectLinuxDialogBackend(linux = true, kde = false, executable = tools("kdialog"))
        )
        assertNull(DesktopPlatform.selectLinuxDialogBackend(linux = true, kde = true, executable = tools()))
        assertNull(DesktopPlatform.selectLinuxDialogBackend(linux = false, kde = true, executable = tools("kdialog", "zenity")))
    }

    @Test
    fun findsExecutableOnlyWhenItIsExecutableFile() {
        val binDir = tempFolder.newFolder("bin")
        val kdialog = File(binDir, "kdialog").apply {
            writeText("#!/bin/sh\nexit 0\n")
            setExecutable(true)
        }
        val notExecutable = File(binDir, "zenity").apply {
            writeText("#!/bin/sh\nexit 0\n")
            setExecutable(false)
        }

        assertEquals(
            kdialog.absolutePath,
            DesktopPlatform.findExecutableIn(listOf(tempFolder.root.absolutePath, binDir.absolutePath), "kdialog")
        )
        assertNull(DesktopPlatform.findExecutableIn(listOf(binDir.absolutePath), "zenity"))
        assertTrue(notExecutable.exists())
        assertNull(DesktopPlatform.findExecutableIn(listOf(binDir.absolutePath), "brak-narzedzia"))
    }

    @Test
    fun buildsKdialogDirectoryCommand() {
        assertEquals(
            listOf("/usr/bin/kdialog", "--getexistingdirectory", "/tmp", "--title", "Wybierz folder"),
            DesktopPlatform.buildKdialogDirectoryCommand("/usr/bin/kdialog", "Wybierz folder", File("/tmp"))
        )
        assertEquals(
            listOf("/usr/bin/kdialog", "--getexistingdirectory", "--title", "Wybierz folder"),
            DesktopPlatform.buildKdialogDirectoryCommand("/usr/bin/kdialog", "Wybierz folder", null)
        )
    }

    @Test
    fun buildsKdialogSaveCommandWithFilter() {
        assertEquals(
            listOf(
                "/usr/bin/kdialog",
                "--getsavefilename",
                "/tmp/Plan_styczen_2028.json",
                "Pliki JSON (*.json *.JSON)",
                "--title",
                "Zapisz plan jako JSON"
            ),
            DesktopPlatform.buildKdialogSaveCommand(
                "/usr/bin/kdialog",
                "Zapisz plan jako JSON",
                "/tmp/Plan_styczen_2028.json",
                listOf("json")
            )
        )
        assertEquals(
            listOf("/usr/bin/kdialog", "--getsavefilename", "/tmp/plik", "--title", "Zapisz"),
            DesktopPlatform.buildKdialogSaveCommand("/usr/bin/kdialog", "Zapisz", "/tmp/plik", emptyList())
        )
    }

    @Test
    fun buildsKdialogOpenCommandWithFilter() {
        assertEquals(
            listOf(
                "/usr/bin/kdialog",
                "--getopenfilename",
                "/home/user",
                "Pliki JSON (*.json *.JSON)",
                "--title",
                "Import planu z pliku JSON"
            ),
            DesktopPlatform.buildKdialogOpenCommand(
                "/usr/bin/kdialog",
                "Import planu z pliku JSON",
                "/home/user",
                listOf(".JSON")
            )
        )
    }

    @Test
    fun kdialogFilterFormatsExtensions() {
        assertEquals("Pliki JSON (*.json *.JSON)", DesktopPlatform.kdialogFilter(listOf("json")))
        assertEquals("Pliki (PDF, JSON) (*.pdf *.PDF *.json *.JSON)", DesktopPlatform.kdialogFilter(listOf("pdf", "json", "json")))
        assertNull(DesktopPlatform.kdialogFilter(emptyList()))
        assertNull(DesktopPlatform.kdialogFilter(listOf("  ", ".")))
    }

    @Test
    fun buildsZenityDirectoryAndFileCommands() {
        assertEquals(
            listOf(
                "/usr/bin/zenity",
                "--file-selection",
                "--directory",
                "--modal",
                "--title=Wybierz folder",
                "--filename=/tmp/"
            ),
            DesktopPlatform.buildZenityDirectoryCommand("/usr/bin/zenity", "Wybierz folder", File("/tmp"))
        )
        assertEquals(
            listOf(
                "/usr/bin/zenity",
                "--file-selection",
                "--save",
                "--confirm-overwrite",
                "--modal",
                "--title=Zapisz plan",
                "--filename=/tmp/Plan.json",
                "--file-filter=Pliki JSON | *.json *.JSON"
            ),
            DesktopPlatform.buildZenitySaveCommand(
                "/usr/bin/zenity",
                "Zapisz plan",
                File("/tmp/Plan.json"),
                listOf("json")
            )
        )
        assertEquals(
            listOf(
                "/usr/bin/zenity",
                "--file-selection",
                "--modal",
                "--title=Import",
                "--filename=/home/user/",
                "--file-filter=Pliki JSON | *.json *.JSON"
            ),
            DesktopPlatform.buildZenityOpenCommand("/usr/bin/zenity", "Import", File("/home/user"), listOf("json"))
        )
        assertEquals("Pliki JSON | *.json *.JSON", DesktopPlatform.zenityFileFilter(listOf("json")))
        assertNull(DesktopPlatform.zenityFileFilter(emptyList()))
    }
}
