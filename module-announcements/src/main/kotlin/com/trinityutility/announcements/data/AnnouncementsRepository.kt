package com.trinityutility.announcements.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Lokalny magazyn dokumentu „Ogłoszenia” w pliku JSON
 * (`announcements/announcements.json` w katalogu danych aplikacji).
 *
 * Dokument jest pojedynczy – zapisujemy go po każdej zmianie, dzięki czemu
 * treść jest odtwarzana po ponownym uruchomieniu aplikacji.
 */
class AnnouncementsRepository(private val file: File) {

    fun load(): AnnouncementDocument {
        if (!file.isFile) return AnnouncementDocument.empty()
        return runCatching { parse(file.readText(Charsets.UTF_8)) }
            .getOrElse { AnnouncementDocument.empty() }
    }

    fun save(document: AnnouncementDocument) {
        file.absoluteFile.parentFile?.mkdirs()
        val tmp = File(file.absoluteFile.parentFile, "${file.name}.tmp")
        tmp.writeText(serialize(document), Charsets.UTF_8)
        runCatching {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        }.getOrElse {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        fun serialize(document: AnnouncementDocument): String {
            val root = JSONObject()
            root.put("version", 1)
            root.put("title", document.title)
            root.put("date", document.date)
            root.put("dateLabel", document.dateLabel)
            root.put("verse", document.verse)
            root.put("verseRef", document.verseRef)
            root.put("documentName", document.documentName)
            val items = JSONArray()
            document.items.forEach { item ->
                items.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("type", if (item.type == AnnouncementItemType.SECTION) "section" else "announcement")
                        .put("heading", item.heading)
                        .put("body", item.body)
                        .put("subpoints", item.subpoints)
                )
            }
            root.put("items", items)
            return root.toString(2)
        }

        fun parse(text: String): AnnouncementDocument {
            if (text.isBlank()) return AnnouncementDocument.empty()
            val root = JSONObject(text)
            val items = mutableListOf<AnnouncementItem>()
            val array = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val type = if (obj.optString("type") == "section") {
                    AnnouncementItemType.SECTION
                } else {
                    AnnouncementItemType.ANNOUNCEMENT
                }
                items.add(
                    AnnouncementItem(
                        id = obj.optString("id").ifBlank { AnnouncementItem.newId() },
                        type = type,
                        heading = obj.optString("heading"),
                        body = obj.optString("body"),
                        subpoints = obj.optString("subpoints")
                    )
                )
            }
            return AnnouncementDocument(
                title = root.optString("title"),
                date = root.optString("date"),
                dateLabel = root.optString("dateLabel"),
                verse = root.optString("verse"),
                verseRef = root.optString("verseRef"),
                documentName = root.optString("documentName").ifBlank { AnnouncementDocument.DEFAULT_DOCUMENT_NAME },
                items = items
            )
        }
    }
}
