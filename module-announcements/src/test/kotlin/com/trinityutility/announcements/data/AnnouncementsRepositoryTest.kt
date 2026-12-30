package com.trinityutility.announcements.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AnnouncementsRepositoryTest {

    @Test
    fun roundTripsDocumentThroughJson() {
        val document = AnnouncementDocument(
            title = "8. Niedziela po Trójcy Świętej",
            date = "2026-07-26",
            dateLabel = "26 lipca 2026",
            verse = "Postępujcie jak dzieci światłości.",
            verseRef = "Ef 5,8b.9",
            documentName = "Ogłoszenia parafialne",
            items = listOf(
                AnnouncementItem.section("Ogłoszenia"),
                AnnouncementItem.announcement(
                    body = "Pierwszy akapit.\n\nDrugi akapit.",
                    subpoints = "Punkt pierwszy\nPunkt drugi"
                )
            )
        )
        val restored = AnnouncementsRepository.parse(AnnouncementsRepository.serialize(document))
        assertEquals(document.title, restored.title)
        assertEquals(document.date, restored.date)
        assertEquals(document.dateLabel, restored.dateLabel)
        assertEquals(document.verse, restored.verse)
        assertEquals(document.verseRef, restored.verseRef)
        assertEquals(document.documentName, restored.documentName)
        assertEquals(document.items.size, restored.items.size)
        assertEquals(AnnouncementItemType.SECTION, restored.items[0].type)
        assertEquals("Ogłoszenia", restored.items[0].heading)
        assertEquals("Pierwszy akapit.\n\nDrugi akapit.", restored.items[1].body)
        assertEquals("Punkt pierwszy\nPunkt drugi", restored.items[1].subpoints)
    }

    @Test
    fun savesAndLoadsFromFile() {
        val dir = Files.createTempDirectory("announcements-repo-test").toFile()
        try {
            val file = File(dir, "announcements.json")
            val repository = AnnouncementsRepository(file)
            val empty = repository.load()
            assertEquals("Ogłoszenia parafialne", empty.documentName)
            assertTrue(empty.items.isEmpty())

            val doc = AnnouncementDocument(
                title = "Adwent",
                documentName = "Ogłoszenia adwentowe",
                items = listOf(AnnouncementItem.announcement("Czuwajcie."))
            )
            repository.save(doc)
            assertTrue(file.isFile)

            val loaded = repository.load()
            assertEquals("Adwent", loaded.title)
            assertEquals("Ogłoszenia adwentowe", loaded.documentName)
            assertEquals(1, loaded.announcementCount)
            assertEquals("Czuwajcie.", loaded.items.first().body)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun fallsBackToEmptyDocumentOnCorruptedFile() {
        val dir = Files.createTempDirectory("announcements-repo-bad").toFile()
        try {
            val file = File(dir, "announcements.json")
            file.writeText("{ niepoprawny json")
            val loaded = AnnouncementsRepository(file).load()
            assertEquals("Ogłoszenia parafialne", loaded.documentName)
            assertTrue(loaded.items.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun restoresDefaultDocumentNameWhenBlank() {
        val restored = AnnouncementsRepository.parse("""{"version":1,"documentName":"","items":[]}""")
        assertEquals("Ogłoszenia parafialne", restored.documentName)
    }
}
