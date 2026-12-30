package com.trinityutility.announcements.data

import java.util.UUID

/** Rodzaj elementu listy ogłoszeń: nagłówek sekcji albo pojedyncze ogłoszenie. */
enum class AnnouncementItemType {
    SECTION,
    ANNOUNCEMENT
}

/**
 * Pojedynczy element dokumentu „Ogłoszenia”.
 *
 * - `SECTION` korzysta z pola [heading],
 * - `ANNOUNCEMENT` korzysta z pól [body] (akapity rozdzielone pustą linią)
 *   oraz [subpoints] (każdy podpunkt w osobnym wierszu).
 */
data class AnnouncementItem(
    val id: String = newId(),
    val type: AnnouncementItemType,
    val heading: String = "",
    val body: String = "",
    val subpoints: String = ""
) {
    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        fun section(heading: String): AnnouncementItem =
            AnnouncementItem(type = AnnouncementItemType.SECTION, heading = heading)

        fun announcement(body: String, subpoints: String = ""): AnnouncementItem =
            AnnouncementItem(type = AnnouncementItemType.ANNOUNCEMENT, body = body, subpoints = subpoints)
    }
}

/**
 * Stan dokumentu modułu „Ogłoszenia”.
 *
 * [date] jest datą w formacie ISO (`RRRR-MM-DD`), a [dateLabel] jej czytelnym
 * zapisem (np. „26 lipca 2026”), który użytkownik może nadpisać ręcznie.
 */
data class AnnouncementDocument(
    val title: String = "",
    val date: String = "",
    val dateLabel: String = "",
    val verse: String = "",
    val verseRef: String = "",
    val documentName: String = "Ogłoszenia parafialne",
    val items: List<AnnouncementItem> = emptyList()
) {
    val announcementCount: Int get() = items.count { it.type == AnnouncementItemType.ANNOUNCEMENT }
    val sectionCount: Int get() = items.count { it.type == AnnouncementItemType.SECTION }

    fun withItemMoved(index: Int, delta: Int): AnnouncementDocument =
        withItemMovedTo(index, index + delta)

    /** Przenosi element z pozycji [index] na pozycję [targetIndex] (indeks w wynikowej liście). */
    fun withItemMovedTo(index: Int, targetIndex: Int): AnnouncementDocument {
        if (index !in items.indices || targetIndex !in items.indices) return this
        if (targetIndex == index) return this
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(targetIndex, moved)
        return copy(items = mutable)
    }

    /** Zwraca kopię dokumentu z duplikatem ogłoszenia [index] wstawionym bezpośrednio pod oryginałem. */
    fun withItemDuplicated(index: Int): AnnouncementDocument {
        if (index !in items.indices) return this
        val original = items[index]
        if (original.type != AnnouncementItemType.ANNOUNCEMENT) return this
        val duplicate = original.copy(id = AnnouncementItem.newId())
        val mutable = items.toMutableList()
        mutable.add(index + 1, duplicate)
        return copy(items = mutable)
    }

    companion object {
        const val DEFAULT_DOCUMENT_NAME = "Ogłoszenia parafialne"

        fun empty(): AnnouncementDocument = AnnouncementDocument(documentName = DEFAULT_DOCUMENT_NAME)
    }
}
