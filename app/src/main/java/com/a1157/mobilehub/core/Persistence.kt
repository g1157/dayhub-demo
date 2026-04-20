package com.a1157.mobilehub.core

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "sync_snapshots")
data class SnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val createdAtEpochMs: Long,
    val payloadJson: String,
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtEpochMs: Long,
    val stage: String,
    val success: Boolean,
    val message: String,
)

@Dao
interface SnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SnapshotEntity)

    @Query("SELECT * FROM sync_snapshots ORDER BY createdAtEpochMs DESC LIMIT 1")
    suspend fun latest(): SnapshotEntity?

    @Query("SELECT * FROM sync_snapshots ORDER BY createdAtEpochMs DESC LIMIT 1")
    fun observeLatest(): Flow<SnapshotEntity?>

    @Query("SELECT * FROM sync_snapshots ORDER BY createdAtEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SnapshotEntity>>

    @Query("SELECT * FROM sync_snapshots ORDER BY createdAtEpochMs DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<SnapshotEntity>

    @Query("DELETE FROM sync_snapshots WHERE createdAtEpochMs < :thresholdEpochMs")
    suspend fun pruneOlderThan(thresholdEpochMs: Long)
}

@Dao
interface SyncLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SyncLogEntity)

    @Query("SELECT * FROM sync_logs ORDER BY createdAtEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SyncLogEntity>>

    @Query("DELETE FROM sync_logs WHERE createdAtEpochMs < :thresholdEpochMs")
    suspend fun pruneOlderThan(thresholdEpochMs: Long)
}

// ─── Journal ────────────────────────────────────────────────────────────────────

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val dateKey: String,          // yyyy-MM-dd, one entry per day
    val mood: Int = 0,                        // 1–5 (😠😔😐😊🤩), 0 = not set
    val text: String = "",
    val imageUri: String? = null,
    val smallJoy: String = "",
    val thoughts: String = "",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Dao
interface JournalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: JournalEntryEntity)

    @Query("SELECT * FROM journal_entries WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): JournalEntryEntity?

    @Query("SELECT * FROM journal_entries WHERE dateKey = :dateKey LIMIT 1")
    fun observeByDate(dateKey: String): Flow<JournalEntryEntity?>

    @Query("SELECT * FROM journal_entries ORDER BY dateKey DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<JournalEntryEntity>>

    @Query("SELECT dateKey, mood FROM journal_entries WHERE dateKey BETWEEN :startDate AND :endDate ORDER BY dateKey")
    fun observeMoodRange(startDate: String, endDate: String): Flow<List<JournalMoodSummary>>

    @Query("SELECT COUNT(*) FROM journal_entries")
    fun observeCount(): Flow<Int>
}

data class JournalMoodSummary(
    val dateKey: String,
    val mood: Int,
)

// ─── Principles ─────────────────────────────────────────────────────────────────

@Entity(tableName = "principles")
data class PrincipleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,                     // "behavior" | "goal" | "insight"
    val content: String,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Dao
interface PrincipleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PrincipleEntity): Long

    @Update
    suspend fun update(entity: PrincipleEntity)

    @Delete
    suspend fun delete(entity: PrincipleEntity)

    @Query("SELECT * FROM principles WHERE isActive = 1 ORDER BY category, createdAtEpochMs")
    fun observeActive(): Flow<List<PrincipleEntity>>

    @Query("SELECT * FROM principles ORDER BY category, createdAtEpochMs")
    fun observeAll(): Flow<List<PrincipleEntity>>

    @Query("SELECT * FROM principles WHERE category = :category AND isActive = 1 ORDER BY createdAtEpochMs")
    suspend fun getByCategory(category: String): List<PrincipleEntity>

    @Query("SELECT * FROM principles WHERE id = :id")
    suspend fun getById(id: Long): PrincipleEntity?
}

// ─── Principle Children / Guardrails ───────────────────────────────────────────

enum class PrincipleChildKind {
    EXPERIMENT,
    GUARDRAIL,
}

enum class GuardrailRuleType {
    DAILY_LIMIT_MS,
    QUIET_HOURS_NO_OPEN,
    LAUNCH_COUNT_LIMIT,
    SESSION_LIMIT_MS,
}

enum class GuardrailActionType {
    RECORD_ONLY,
    NOTIFY,
    FRICTION,
}

enum class GuardrailStatus {
    SAFE,
    WARNING,
    VIOLATED,
}

enum class GuardrailTriggerSource {
    WORKER,
    MANUAL_SYNC,
    ACCESSIBILITY,
}

@Entity(
    tableName = "principle_children",
    indices = [
        Index("principleId"),
        Index("kind"),
        Index("isActive"),
    ],
)
data class PrincipleChildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val principleId: Long,
    val kind: String,                        // "experiment" | "guardrail"
    val title: String,
    val note: String = "",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "guardrail_rules",
    indices = [
        Index("childId"),
        Index("isEnabled"),
        Index("targetPackageName"),
    ],
)
data class GuardrailRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val targetPackageName: String,
    val ruleType: String,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val windowStartMinuteOfDay: Int? = null,
    val windowEndMinuteOfDay: Int? = null,
    val actionType: String = GuardrailActionType.NOTIFY.storageValue,
    val cooldownMinutes: Int = 30,
    val isEnabled: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "guardrail_runtime")
data class GuardrailRuntimeEntity(
    @PrimaryKey val ruleId: Long,
    val currentStatus: String = GuardrailStatus.SAFE.storageValue,
    val currentDateKey: String = "",
    val currentObservedMs: Long = 0L,
    val currentObservedLaunchCount: Int = 0,
    val currentMessage: String = "",
    val lastEvaluatedAtEpochMs: Long = 0L,
    val lastTriggeredAtEpochMs: Long? = null,
    val lastNotifiedAtEpochMs: Long? = null,
)

@Entity(
    tableName = "guardrail_events",
    indices = [
        Index("childId"),
        Index("ruleId"),
        Index("createdAtEpochMs"),
        Index(value = ["ruleId", "dedupeKey"], unique = true),
    ],
)
data class GuardrailEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val ruleId: Long,
    val status: String,
    val triggerSource: String,
    val packageName: String,
    val dateKey: String,
    val windowStartEpochMs: Long,
    val windowEndEpochMs: Long,
    val observedMs: Long = 0L,
    val observedLaunchCount: Int = 0,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val message: String,
    val dedupeKey: String,
    val createdAtEpochMs: Long,
)

private val PrincipleChildKind.storageValue: String
    get() = name.lowercase()

private val GuardrailRuleType.storageValue: String
    get() = name.lowercase()

private val GuardrailActionType.storageValue: String
    get() = name.lowercase()

private val GuardrailStatus.storageValue: String
    get() = name.lowercase()

private val GuardrailTriggerSource.storageValue: String
    get() = name.lowercase()

@Dao
interface PrincipleChildDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PrincipleChildEntity): Long

    @Update
    suspend fun update(entity: PrincipleChildEntity)

    @Delete
    suspend fun delete(entity: PrincipleChildEntity)

    @Query("SELECT * FROM principle_children ORDER BY principleId, sortOrder, createdAtEpochMs")
    fun observeAll(): Flow<List<PrincipleChildEntity>>

    @Query("SELECT * FROM principle_children WHERE principleId = :principleId ORDER BY sortOrder, createdAtEpochMs")
    fun observeByPrinciple(principleId: Long): Flow<List<PrincipleChildEntity>>

    @Query("SELECT * FROM principle_children WHERE principleId = :principleId ORDER BY sortOrder, createdAtEpochMs")
    suspend fun getByPrinciple(principleId: Long): List<PrincipleChildEntity>

    @Query("SELECT * FROM principle_children WHERE principleId = :principleId AND kind = :kind AND isActive = 1 ORDER BY sortOrder, createdAtEpochMs")
    suspend fun getActiveByKind(principleId: Long, kind: String): List<PrincipleChildEntity>

    @Query("SELECT * FROM principle_children WHERE id = :id")
    suspend fun getById(id: Long): PrincipleChildEntity?
}

@Dao
interface GuardrailRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GuardrailRuleEntity): Long

    @Update
    suspend fun update(entity: GuardrailRuleEntity)

    @Delete
    suspend fun delete(entity: GuardrailRuleEntity)

    @Query("SELECT * FROM guardrail_rules ORDER BY childId, createdAtEpochMs")
    fun observeAll(): Flow<List<GuardrailRuleEntity>>

    @Query("SELECT * FROM guardrail_rules WHERE childId = :childId ORDER BY createdAtEpochMs")
    fun observeByChild(childId: Long): Flow<List<GuardrailRuleEntity>>

    @Query("SELECT * FROM guardrail_rules WHERE childId = :childId ORDER BY createdAtEpochMs")
    suspend fun getByChild(childId: Long): List<GuardrailRuleEntity>

    @Query("SELECT * FROM guardrail_rules WHERE isEnabled = 1 ORDER BY createdAtEpochMs")
    suspend fun getActiveRules(): List<GuardrailRuleEntity>

    @Query("SELECT * FROM guardrail_rules WHERE id = :id")
    suspend fun getById(id: Long): GuardrailRuleEntity?
}

@Dao
interface GuardrailRuntimeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GuardrailRuntimeEntity)

    @Query("SELECT * FROM guardrail_runtime ORDER BY lastEvaluatedAtEpochMs DESC")
    fun observeAll(): Flow<List<GuardrailRuntimeEntity>>

    @Query("SELECT * FROM guardrail_runtime WHERE ruleId = :ruleId LIMIT 1")
    fun observeByRule(ruleId: Long): Flow<GuardrailRuntimeEntity?>

    @Query("SELECT * FROM guardrail_runtime WHERE ruleId = :ruleId LIMIT 1")
    suspend fun getByRule(ruleId: Long): GuardrailRuntimeEntity?

    @Query(
        """
        SELECT * FROM guardrail_runtime
        ORDER BY
            CASE currentStatus
                WHEN 'violated' THEN 2
                WHEN 'warning' THEN 1
                ELSE 0
            END DESC,
            COALESCE(lastTriggeredAtEpochMs, 0) DESC,
            lastEvaluatedAtEpochMs DESC
        LIMIT 1
        """,
    )
    fun observeTopUrgent(): Flow<GuardrailRuntimeEntity?>

    @Query(
        """
        SELECT * FROM guardrail_runtime
        ORDER BY
            CASE currentStatus
                WHEN 'violated' THEN 2
                WHEN 'warning' THEN 1
                ELSE 0
            END DESC,
            COALESCE(lastTriggeredAtEpochMs, 0) DESC,
            lastEvaluatedAtEpochMs DESC
        LIMIT 1
        """,
    )
    suspend fun getTopUrgent(): GuardrailRuntimeEntity?
}

@Dao
interface GuardrailEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: GuardrailEventEntity): Long

    @Query("SELECT * FROM guardrail_events WHERE dateKey = :dateKey ORDER BY createdAtEpochMs DESC")
    suspend fun getByDate(dateKey: String): List<GuardrailEventEntity>

    @Query(
        """
        SELECT * FROM guardrail_events
        WHERE createdAtEpochMs BETWEEN :startEpochMs AND :endEpochMs
        ORDER BY createdAtEpochMs DESC
        """,
    )
    suspend fun getRange(startEpochMs: Long, endEpochMs: Long): List<GuardrailEventEntity>

    @Query("SELECT * FROM guardrail_events WHERE ruleId = :ruleId ORDER BY createdAtEpochMs DESC LIMIT 1")
    suspend fun latestByRule(ruleId: Long): GuardrailEventEntity?
}

@Database(
    entities = [
        SnapshotEntity::class,
        SyncLogEntity::class,
        JournalEntryEntity::class,
        PrincipleEntity::class,
        PrincipleChildEntity::class,
        GuardrailRuleEntity::class,
        GuardrailRuntimeEntity::class,
        GuardrailEventEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class HubDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun journalDao(): JournalDao
    abstract fun principleDao(): PrincipleDao
    abstract fun principleChildDao(): PrincipleChildDao
    abstract fun guardrailRuleDao(): GuardrailRuleDao
    abstract fun guardrailRuntimeDao(): GuardrailRuntimeDao
    abstract fun guardrailEventDao(): GuardrailEventDao
}

class SnapshotStore(
    private val snapshotDao: SnapshotDao,
    private val syncLogDao: SyncLogDao,
    private val json: Json,
) {
    suspend fun latestSnapshot(): SyncSnapshot? {
        return snapshotDao.latest()?.let { entity ->
            json.decodeFromString<SyncSnapshot>(entity.payloadJson)
        }
    }

    fun observeLatestSnapshot(): Flow<SyncSnapshot?> {
        return snapshotDao.observeLatest().map { entity ->
            entity?.let { json.decodeFromString<SyncSnapshot>(it.payloadJson) }
        }
    }

    fun observeRecentSnapshots(limit: Int = 7): Flow<List<SyncSnapshot>> {
        return snapshotDao.observeRecent(limit).map { entities ->
            entities.map { entity -> json.decodeFromString<SyncSnapshot>(entity.payloadJson) }
        }
    }

    suspend fun recentSnapshots(limit: Int = 7): List<SyncSnapshot> {
        return snapshotDao.recent(limit).map { entity ->
            json.decodeFromString<SyncSnapshot>(entity.payloadJson)
        }
    }

    fun observeRecentLogs(limit: Int = 20): Flow<List<SyncLogRecord>> {
        return syncLogDao.observeRecent(limit).map { logs ->
            logs.map {
                SyncLogRecord(
                    createdAtEpochMs = it.createdAtEpochMs,
                    stage = it.stage,
                    success = it.success,
                    message = it.message,
                )
            }
        }
    }

    suspend fun saveSnapshot(snapshot: SyncSnapshot) {
        snapshotDao.insert(
            SnapshotEntity(
                dateKey = snapshot.context.dateKey,
                createdAtEpochMs = snapshot.createdAtEpochMs,
                payloadJson = json.encodeToString(snapshot),
            ),
        )
    }

    suspend fun appendLog(stage: String, success: Boolean, message: String) {
        syncLogDao.insert(
            SyncLogEntity(
                createdAtEpochMs = System.currentTimeMillis(),
                stage = stage,
                success = success,
                message = message,
            ),
        )
    }

    suspend fun prune(retentionDays: Int) {
        val safeDays = retentionDays.coerceAtLeast(1)
        val threshold = System.currentTimeMillis() - safeDays * 24L * 60L * 60L * 1000L
        snapshotDao.pruneOlderThan(threshold)
        syncLogDao.pruneOlderThan(threshold)
    }
}

// ─── Journal Store ──────────────────────────────────────────────────────────────

class JournalStore(private val dao: JournalDao) {

    fun observeByDate(dateKey: String): Flow<JournalEntryEntity?> = dao.observeByDate(dateKey)

    fun observeAll(): Flow<List<JournalEntryEntity>> = dao.observeAll()

    fun observeRecent(limit: Int = 30): Flow<List<JournalEntryEntity>> = dao.observeRecent(limit)

    fun observeMoodRange(startDate: String, endDate: String): Flow<List<JournalMoodSummary>> =
        dao.observeMoodRange(startDate, endDate)

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun getByDate(dateKey: String): JournalEntryEntity? = dao.getByDate(dateKey)

    suspend fun save(
        dateKey: String,
        mood: Int,
        text: String,
        imageUri: String?,
        smallJoy: String,
        thoughts: String,
    ) {
        val now = System.currentTimeMillis()
        val existing = dao.getByDate(dateKey)
        dao.upsert(
            JournalEntryEntity(
                dateKey = dateKey,
                mood = mood,
                text = text,
                imageUri = imageUri,
                smallJoy = smallJoy,
                thoughts = thoughts,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            ),
        )
    }
}

// ─── Principle Store ────────────────────────────────────────────────────────────

class PrincipleStore(private val dao: PrincipleDao) {

    fun observeActive(): Flow<List<PrincipleEntity>> = dao.observeActive()

    fun observeAll(): Flow<List<PrincipleEntity>> = dao.observeAll()

    suspend fun add(category: String, content: String): Long {
        val now = System.currentTimeMillis()
        return dao.upsert(
            PrincipleEntity(
                category = category,
                content = content,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
    }

    suspend fun update(id: Long, content: String) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(content = content, updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun toggleActive(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(isActive = !entity.isActive, updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.delete(entity)
    }

    suspend fun getById(id: Long): PrincipleEntity? = dao.getById(id)

    suspend fun getByCategory(category: String): List<PrincipleEntity> = dao.getByCategory(category)
}

class PrincipleChildStore(private val dao: PrincipleChildDao) {

    fun observeAll(): Flow<List<PrincipleChildEntity>> = dao.observeAll()

    fun observeByPrinciple(principleId: Long): Flow<List<PrincipleChildEntity>> = dao.observeByPrinciple(principleId)

    suspend fun getByPrinciple(principleId: Long): List<PrincipleChildEntity> = dao.getByPrinciple(principleId)

    suspend fun getById(id: Long): PrincipleChildEntity? = dao.getById(id)

    suspend fun getActiveExperiments(principleId: Long): List<PrincipleChildEntity> =
        dao.getActiveByKind(principleId, PrincipleChildKind.EXPERIMENT.storageValue)

    suspend fun getActiveGuardrails(principleId: Long): List<PrincipleChildEntity> =
        dao.getActiveByKind(principleId, PrincipleChildKind.GUARDRAIL.storageValue)

    suspend fun addExperiment(principleId: Long, title: String, note: String = "", sortOrder: Int = 0): Long =
        add(principleId, PrincipleChildKind.EXPERIMENT, title, note, sortOrder)

    suspend fun addGuardrail(principleId: Long, title: String, note: String = "", sortOrder: Int = 0): Long =
        add(principleId, PrincipleChildKind.GUARDRAIL, title, note, sortOrder)

    private suspend fun add(
        principleId: Long,
        kind: PrincipleChildKind,
        title: String,
        note: String,
        sortOrder: Int,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.upsert(
            PrincipleChildEntity(
                principleId = principleId,
                kind = kind.storageValue,
                title = title,
                note = note,
                sortOrder = sortOrder,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
    }

    suspend fun update(id: Long, title: String, note: String, sortOrder: Int) {
        val entity = dao.getById(id) ?: return
        dao.update(
            entity.copy(
                title = title,
                note = note,
                sortOrder = sortOrder,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun toggleActive(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(isActive = !entity.isActive, updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.delete(entity)
    }
}

class GuardrailRuleStore(private val dao: GuardrailRuleDao) {

    fun observeAll(): Flow<List<GuardrailRuleEntity>> = dao.observeAll()

    fun observeByChild(childId: Long): Flow<List<GuardrailRuleEntity>> = dao.observeByChild(childId)

    suspend fun getByChild(childId: Long): List<GuardrailRuleEntity> = dao.getByChild(childId)

    suspend fun getActiveRules(): List<GuardrailRuleEntity> = dao.getActiveRules()

    suspend fun getById(id: Long): GuardrailRuleEntity? = dao.getById(id)

    suspend fun add(
        childId: Long,
        targetPackageName: String,
        ruleType: GuardrailRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
        actionType: GuardrailActionType = GuardrailActionType.NOTIFY,
        cooldownMinutes: Int = 30,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.upsert(
            GuardrailRuleEntity(
                childId = childId,
                targetPackageName = targetPackageName,
                ruleType = ruleType.storageValue,
                thresholdMs = thresholdMs,
                thresholdLaunchCount = thresholdLaunchCount,
                windowStartMinuteOfDay = windowStartMinuteOfDay,
                windowEndMinuteOfDay = windowEndMinuteOfDay,
                actionType = actionType.storageValue,
                cooldownMinutes = cooldownMinutes,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
    }

    suspend fun update(
        id: Long,
        targetPackageName: String,
        ruleType: GuardrailRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
        cooldownMinutes: Int = 30,
    ) {
        val entity = dao.getById(id) ?: return
        dao.update(
            entity.copy(
                targetPackageName = targetPackageName,
                ruleType = ruleType.storageValue,
                thresholdMs = thresholdMs,
                thresholdLaunchCount = thresholdLaunchCount,
                windowStartMinuteOfDay = windowStartMinuteOfDay,
                windowEndMinuteOfDay = windowEndMinuteOfDay,
                cooldownMinutes = cooldownMinutes,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(isEnabled = enabled, updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) {
        val entity = dao.getById(id) ?: return
        dao.delete(entity)
    }
}

class GuardrailRuntimeStore(private val dao: GuardrailRuntimeDao) {

    fun observeAll(): Flow<List<GuardrailRuntimeEntity>> = dao.observeAll()

    fun observeByRule(ruleId: Long): Flow<GuardrailRuntimeEntity?> = dao.observeByRule(ruleId)

    fun observeTopUrgent(): Flow<GuardrailRuntimeEntity?> = dao.observeTopUrgent()

    suspend fun getByRule(ruleId: Long): GuardrailRuntimeEntity? = dao.getByRule(ruleId)

    suspend fun getTopUrgent(): GuardrailRuntimeEntity? = dao.getTopUrgent()

    suspend fun upsert(entity: GuardrailRuntimeEntity) = dao.upsert(entity)
}

class GuardrailEventStore(private val dao: GuardrailEventDao) {

    suspend fun insertIfNew(entity: GuardrailEventEntity): Boolean = dao.insert(entity) != -1L

    suspend fun getByDate(dateKey: String): List<GuardrailEventEntity> = dao.getByDate(dateKey)

    suspend fun getRange(startEpochMs: Long, endEpochMs: Long): List<GuardrailEventEntity> =
        dao.getRange(startEpochMs, endEpochMs)

    suspend fun latestByRule(ruleId: Long): GuardrailEventEntity? = dao.latestByRule(ruleId)
}
