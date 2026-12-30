package com.trinityutility.plan.data

import kotlinx.coroutines.flow.Flow
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.Statement

interface PlanDao {
    fun observeParishSettings(): Flow<ParishSettingsEntity?>
    suspend fun getParishSettingsOnce(): ParishSettingsEntity?
    suspend fun upsertParishSettings(settings: ParishSettingsEntity)

    fun observeChurchLocations(): Flow<List<ChurchLocationEntity>>
    suspend fun getChurchLocationsOnce(): List<ChurchLocationEntity>
    suspend fun upsertChurchLocation(location: ChurchLocationEntity): Long
    suspend fun deleteChurchLocationById(id: Long)

    fun observeAllPlansWithDetails(): Flow<List<PlanWithDetails>>
    suspend fun getMostRecentPlanId(): Long?

    fun observePlanWithDetails(planId: Long): Flow<PlanWithDetails?>
    suspend fun getPlanWithDetailsOnce(planId: Long): PlanWithDetails?

    suspend fun insertPlan(plan: MonthlyPlanEntity): Long
    suspend fun updatePlan(plan: MonthlyPlanEntity)
    suspend fun deletePlanById(planId: Long)

    suspend fun insertBlock(block: DocumentBlockEntity): Long
    suspend fun insertBlocks(blocks: List<DocumentBlockEntity>)
    suspend fun updateBlock(block: DocumentBlockEntity)
    suspend fun deleteBlockById(blockId: Long)
    suspend fun getBlockById(blockId: Long): DocumentBlockEntity?
    suspend fun getBlocksAt(planId: Long, pageIndex: Int, slotIndex: Int): List<DocumentBlockEntity>

    suspend fun moveOrSwapBlock(
        planId: Long,
        blockId: Long,
        toPage: Int,
        toSlot: Int,
        toSubSlot: Int
    )
}

/** Implementacja [PlanDao] na bazie SQLite (JDBC). */
internal class SqlitePlanDao(private val db: AppDatabase) : PlanDao {

    // ---- parish_settings ----

    override fun observeParishSettings(): Flow<ParishSettingsEntity?> =
        db.observe { conn -> queryParishSettings(conn) }

    override suspend fun getParishSettingsOnce(): ParishSettingsEntity? =
        db.readAsync { conn -> queryParishSettings(conn) }

    override suspend fun upsertParishSettings(settings: ParishSettingsEntity) {
        db.writeAsync { conn ->
        conn.prepareStatement(
            """
            INSERT OR REPLACE INTO parish_settings (
                id, parishNameLine1, parishNameLine2, parishNameLine3, headerBadgeText,
                addressPhone, websiteEmail, youtubeNote, socialLinks,
                defaultConcertsVenueNote, defaultMeetingsVenueNote, savedPastorsCsv, planFontStyle
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { st ->
            st.setInt(1, settings.id)
            st.setString(2, settings.parishNameLine1)
            st.setString(3, settings.parishNameLine2)
            st.setString(4, settings.parishNameLine3)
            st.setString(5, settings.headerBadgeText)
            st.setString(6, settings.addressPhone)
            st.setString(7, settings.websiteEmail)
            st.setString(8, settings.youtubeNote)
            st.setString(9, settings.socialLinks)
            st.setString(10, settings.defaultConcertsVenueNote)
            st.setString(11, settings.defaultMeetingsVenueNote)
            st.setString(12, settings.savedPastorsCsv)
            st.setString(13, settings.planFontStyle)
            st.executeUpdate()
        }
        Unit
        }
    }

    private fun queryParishSettings(conn: Connection): ParishSettingsEntity? {
        conn.prepareStatement("SELECT * FROM parish_settings WHERE id = 1").use { st ->
            st.executeQuery().use { rs ->
                return if (rs.next()) Rows.parishSettings(rs) else null
            }
        }
    }

    // ---- church_locations ----

    override fun observeChurchLocations(): Flow<List<ChurchLocationEntity>> =
        db.observe { conn -> queryChurchLocations(conn) }

    override suspend fun getChurchLocationsOnce(): List<ChurchLocationEntity> =
        db.readAsync { conn -> queryChurchLocations(conn) }

    private fun queryChurchLocations(conn: Connection): List<ChurchLocationEntity> {
        val result = mutableListOf<ChurchLocationEntity>()
        conn.prepareStatement("SELECT * FROM church_locations ORDER BY sortOrder ASC, id ASC").use { st ->
            st.executeQuery().use { rs ->
                while (rs.next()) result.add(Rows.churchLocation(rs))
            }
        }
        return result
    }

    override suspend fun upsertChurchLocation(location: ChurchLocationEntity): Long = db.writeAsync { conn ->
        if (location.id == 0L) {
            conn.prepareStatement(
                "INSERT OR REPLACE INTO church_locations (name, address, defaultTimesCsv, sortOrder) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS
            ).use { st ->
                st.setString(1, location.name)
                st.setString(2, location.address)
                st.setString(3, location.defaultTimesCsv)
                st.setInt(4, location.sortOrder)
                st.executeUpdate()
                lastInsertRowId(conn)
            }
        } else {
            conn.prepareStatement(
                "INSERT OR REPLACE INTO church_locations (id, name, address, defaultTimesCsv, sortOrder) VALUES (?, ?, ?, ?, ?)"
            ).use { st ->
                st.setLong(1, location.id)
                st.setString(2, location.name)
                st.setString(3, location.address)
                st.setString(4, location.defaultTimesCsv)
                st.setInt(5, location.sortOrder)
                st.executeUpdate()
            }
            location.id
        }
    }

    override suspend fun deleteChurchLocationById(id: Long) = db.writeAsync { conn ->
        conn.prepareStatement("DELETE FROM church_locations WHERE id = ?").use { st ->
            st.setLong(1, id)
            st.executeUpdate()
        }
        Unit
    }

    // ---- monthly_plans ----

    override fun observeAllPlansWithDetails(): Flow<List<PlanWithDetails>> =
        db.observe { conn ->
            val plans = mutableListOf<MonthlyPlanEntity>()
            conn.prepareStatement("SELECT * FROM monthly_plans ORDER BY updatedAtMillis DESC, year DESC, month DESC").use { st ->
                st.executeQuery().use { rs ->
                    while (rs.next()) plans.add(Rows.monthlyPlan(rs))
                }
            }
            val blocksByPlan = queryAllBlocks(conn).groupBy { it.planId }
            plans.map { PlanWithDetails(it, blocksByPlan[it.id].orEmpty()) }
        }

    override suspend fun getMostRecentPlanId(): Long? = db.readAsync { conn ->
        conn.prepareStatement("SELECT id FROM monthly_plans ORDER BY updatedAtMillis DESC LIMIT 1").use { st ->
            st.executeQuery().use { rs -> if (rs.next()) rs.getLong(1) else null }
        }
    }

    override fun observePlanWithDetails(planId: Long): Flow<PlanWithDetails?> =
        db.observe { conn -> queryPlanWithDetails(conn, planId) }

    override suspend fun getPlanWithDetailsOnce(planId: Long): PlanWithDetails? =
        db.readAsync { conn -> queryPlanWithDetails(conn, planId) }

    private fun queryPlanWithDetails(conn: Connection, planId: Long): PlanWithDetails? {
        val plan = conn.prepareStatement("SELECT * FROM monthly_plans WHERE id = ?").use { st ->
            st.setLong(1, planId)
            st.executeQuery().use { rs -> if (rs.next()) Rows.monthlyPlan(rs) else null }
        } ?: return null
        val blocks = mutableListOf<DocumentBlockEntity>()
        conn.prepareStatement("SELECT * FROM document_blocks WHERE planId = ? ORDER BY pageIndex, slotIndex, subSlotIndex, id").use { st ->
            st.setLong(1, planId)
            st.executeQuery().use { rs ->
                while (rs.next()) blocks.add(Rows.documentBlock(rs))
            }
        }
        return PlanWithDetails(plan, blocks)
    }

    private fun queryAllBlocks(conn: Connection): List<DocumentBlockEntity> {
        val blocks = mutableListOf<DocumentBlockEntity>()
        conn.prepareStatement("SELECT * FROM document_blocks ORDER BY planId, pageIndex, slotIndex, subSlotIndex, id").use { st ->
            st.executeQuery().use { rs ->
                while (rs.next()) blocks.add(Rows.documentBlock(rs))
            }
        }
        return blocks
    }

    override suspend fun insertPlan(plan: MonthlyPlanEntity): Long = db.writeAsync { conn ->
        val id = if (plan.id == 0L) null else plan.id
        conn.prepareStatement(
            """
            INSERT OR REPLACE INTO monthly_plans (
                id, year, month, quoteText, quoteReference, quoteSourceUrl,
                concertsSubtitle, meetingsSubtitle, compactMode, updatedAtMillis
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { st ->
            Rows.bindNullableLong(st, 1, id)
            st.setInt(2, plan.year)
            st.setInt(3, plan.month)
            st.setString(4, plan.quoteText)
            st.setString(5, plan.quoteReference)
            st.setString(6, plan.quoteSourceUrl)
            st.setString(7, plan.concertsSubtitle)
            st.setString(8, plan.meetingsSubtitle)
            st.setInt(9, if (plan.compactMode) 1 else 0)
            st.setLong(10, plan.updatedAtMillis)
            st.executeUpdate()
        }
        if (id != null) id else lastInsertRowId(conn)
    }

    override suspend fun updatePlan(plan: MonthlyPlanEntity) = db.writeAsync { conn ->
        conn.prepareStatement(
            """
            UPDATE monthly_plans SET year = ?, month = ?, quoteText = ?, quoteReference = ?,
                quoteSourceUrl = ?, concertsSubtitle = ?, meetingsSubtitle = ?, compactMode = ?, updatedAtMillis = ?
            WHERE id = ?
            """.trimIndent()
        ).use { st ->
            st.setInt(1, plan.year)
            st.setInt(2, plan.month)
            st.setString(3, plan.quoteText)
            st.setString(4, plan.quoteReference)
            st.setString(5, plan.quoteSourceUrl)
            st.setString(6, plan.concertsSubtitle)
            st.setString(7, plan.meetingsSubtitle)
            st.setInt(8, if (plan.compactMode) 1 else 0)
            st.setLong(9, plan.updatedAtMillis)
            st.setLong(10, plan.id)
            st.executeUpdate()
        }
        Unit
    }

    override suspend fun deletePlanById(planId: Long) = db.writeAsync { conn ->
        conn.prepareStatement("DELETE FROM monthly_plans WHERE id = ?").use { st ->
            st.setLong(1, planId)
            st.executeUpdate()
        }
        Unit
    }

    // ---- document_blocks ----

    override suspend fun insertBlock(block: DocumentBlockEntity): Long = db.writeAsync { conn ->
        insertBlockInternal(conn, block)
    }

    override suspend fun insertBlocks(blocks: List<DocumentBlockEntity>) {
        if (blocks.isEmpty()) return
        db.writeAsync { conn ->
            blocks.forEach { insertBlockInternal(conn, it) }
        }
    }

    private fun insertBlockInternal(conn: Connection, block: DocumentBlockEntity): Long {
        val id = if (block.id == 0L) null else block.id
        conn.prepareStatement(
            """
            INSERT OR REPLACE INTO document_blocks (
                id, planId, pageIndex, slotIndex, blockKind, title, subtitle,
                dayOfMonth, timeText, slotsJson, subSlotIndex
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { st ->
            Rows.bindNullableLong(st, 1, id)
            st.setLong(2, block.planId)
            st.setInt(3, block.pageIndex)
            st.setInt(4, block.slotIndex)
            st.setString(5, block.blockKind)
            st.setString(6, block.title)
            st.setString(7, block.subtitle)
            st.setInt(8, block.dayOfMonth)
            st.setString(9, block.timeText)
            st.setString(10, block.slotsJson)
            st.setInt(11, block.subSlotIndex)
            st.executeUpdate()
        }
        return if (id != null) id else lastInsertRowId(conn)
    }

    override suspend fun updateBlock(block: DocumentBlockEntity) = db.writeAsync { conn ->
        conn.prepareStatement(
            """
            UPDATE document_blocks SET planId = ?, pageIndex = ?, slotIndex = ?, blockKind = ?,
                title = ?, subtitle = ?, dayOfMonth = ?, timeText = ?, slotsJson = ?, subSlotIndex = ?
            WHERE id = ?
            """.trimIndent()
        ).use { st ->
            st.setLong(1, block.planId)
            st.setInt(2, block.pageIndex)
            st.setInt(3, block.slotIndex)
            st.setString(4, block.blockKind)
            st.setString(5, block.title)
            st.setString(6, block.subtitle)
            st.setInt(7, block.dayOfMonth)
            st.setString(8, block.timeText)
            st.setString(9, block.slotsJson)
            st.setInt(10, block.subSlotIndex)
            st.setLong(11, block.id)
            st.executeUpdate()
        }
        Unit
    }

    override suspend fun deleteBlockById(blockId: Long) = db.writeAsync { conn ->
        conn.prepareStatement("DELETE FROM document_blocks WHERE id = ?").use { st ->
            st.setLong(1, blockId)
            st.executeUpdate()
        }
        Unit
    }

    override suspend fun getBlockById(blockId: Long): DocumentBlockEntity? = db.readAsync { conn ->
        conn.prepareStatement("SELECT * FROM document_blocks WHERE id = ? LIMIT 1").use { st ->
            st.setLong(1, blockId)
            st.executeQuery().use { rs -> if (rs.next()) Rows.documentBlock(rs) else null }
        }
    }

    override suspend fun getBlocksAt(planId: Long, pageIndex: Int, slotIndex: Int): List<DocumentBlockEntity> =
        db.readAsync { conn -> blocksAt(conn, planId, pageIndex, slotIndex) }

    private fun blocksAt(conn: Connection, planId: Long, pageIndex: Int, slotIndex: Int): List<DocumentBlockEntity> {
        val result = mutableListOf<DocumentBlockEntity>()
        conn.prepareStatement(
            "SELECT * FROM document_blocks WHERE planId = ? AND pageIndex = ? AND slotIndex = ? ORDER BY subSlotIndex ASC, id ASC"
        ).use { st ->
            st.setLong(1, planId)
            st.setInt(2, pageIndex)
            st.setInt(3, slotIndex)
            st.executeQuery().use { rs ->
                while (rs.next()) result.add(Rows.documentBlock(rs))
            }
        }
        return result
    }

    private fun blockById(conn: Connection, blockId: Long): DocumentBlockEntity? =
        conn.prepareStatement("SELECT * FROM document_blocks WHERE id = ? LIMIT 1").use { st ->
            st.setLong(1, blockId)
            st.executeQuery().use { rs -> if (rs.next()) Rows.documentBlock(rs) else null }
        }

    private fun updateBlockInternal(conn: Connection, block: DocumentBlockEntity) {
        conn.prepareStatement(
            """
            UPDATE document_blocks SET planId = ?, pageIndex = ?, slotIndex = ?, blockKind = ?,
                title = ?, subtitle = ?, dayOfMonth = ?, timeText = ?, slotsJson = ?, subSlotIndex = ?
            WHERE id = ?
            """.trimIndent()
        ).use { st ->
            st.setLong(1, block.planId)
            st.setInt(2, block.pageIndex)
            st.setInt(3, block.slotIndex)
            st.setString(4, block.blockKind)
            st.setString(5, block.title)
            st.setString(6, block.subtitle)
            st.setInt(7, block.dayOfMonth)
            st.setString(8, block.timeText)
            st.setString(9, block.slotsJson)
            st.setInt(10, block.subSlotIndex)
            st.setLong(11, block.id)
            st.executeUpdate()
        }
    }

    override suspend fun moveOrSwapBlock(
        planId: Long,
        blockId: Long,
        toPage: Int,
        toSlot: Int,
        toSubSlot: Int
    ) = db.writeAsync { conn ->
        val source = blockById(conn, blockId) ?: return@writeAsync
        if (source.planId != planId) return@writeAsync
        val normalizedSub = if (source.kind().isHalfSlot()) toSubSlot.coerceIn(0, 1) else 0
        if (source.pageIndex == toPage && source.slotIndex == toSlot && source.subSlotIndex == normalizedSub) {
            return@writeAsync
        }

        val targetBlocks = blocksAt(conn, planId, toPage, toSlot)
        if (source.kind().isHalfSlot()) {
            val fullTarget = targetBlocks.firstOrNull { !it.kind().isHalfSlot() }
            if (fullTarget != null) {
                val sourceSiblings = blocksAt(conn, planId, source.pageIndex, source.slotIndex)
                if (sourceSiblings.size <= 1) {
                    updateBlockInternal(
                        conn,
                        source.copy(pageIndex = toPage, slotIndex = toSlot, subSlotIndex = 0)
                    )
                    updateBlockInternal(
                        conn,
                        fullTarget.copy(pageIndex = source.pageIndex, slotIndex = source.slotIndex, subSlotIndex = 0)
                    )
                }
            } else {
                val occupant = targetBlocks.firstOrNull { it.subSlotIndex == normalizedSub }
                if (occupant == null) {
                    updateBlockInternal(
                        conn,
                        source.copy(pageIndex = toPage, slotIndex = toSlot, subSlotIndex = normalizedSub)
                    )
                } else {
                    updateBlockInternal(
                        conn,
                        source.copy(pageIndex = toPage, slotIndex = toSlot, subSlotIndex = normalizedSub)
                    )
                    updateBlockInternal(
                        conn,
                        occupant.copy(
                            pageIndex = source.pageIndex,
                            slotIndex = source.slotIndex,
                            subSlotIndex = source.subSlotIndex
                        )
                    )
                }
            }
        } else {
            when {
                targetBlocks.isEmpty() -> {
                    updateBlockInternal(
                        conn,
                        source.copy(pageIndex = toPage, slotIndex = toSlot, subSlotIndex = 0)
                    )
                }
                targetBlocks.size == 1 -> {
                    val target = targetBlocks.first()
                    updateBlockInternal(
                        conn,
                        source.copy(pageIndex = toPage, slotIndex = toSlot, subSlotIndex = 0)
                    )
                    updateBlockInternal(
                        conn,
                        target.copy(pageIndex = source.pageIndex, slotIndex = source.slotIndex, subSlotIndex = 0)
                    )
                }
            }
        }
    }

    private fun lastInsertRowId(conn: Connection): Long {
        conn.prepareStatement("SELECT last_insert_rowid()").use { st ->
            st.executeQuery().use { rs ->
                return if (rs.next()) rs.getLong(1) else 0L
            }
        }
    }
}
