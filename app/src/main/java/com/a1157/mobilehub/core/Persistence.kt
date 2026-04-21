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

    @Query("DELETE FROM journal_entries")
    suspend fun clearAll()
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

    @Query("DELETE FROM principles")
    suspend fun clearAll()
}

// ─── Principle Rules / Detectable Rule Execution ──────────────────────────────

enum class PrincipleRuleKind {
    EXPERIMENT,
    GUARDRAIL,
}

enum class DetectableRuleType {
    DAILY_LIMIT_MS,
    QUIET_HOURS_NO_OPEN,
    LAUNCH_COUNT_LIMIT,
    SESSION_LIMIT_MS,
}

enum class DetectableRuleActionType {
    RECORD_ONLY,
    NOTIFY,
    FRICTION,
}

enum class DetectableRuleStatus {
    SAFE,
    WARNING,
    VIOLATED,
}

enum class DetectableRuleTriggerSource {
    WORKER,
    MANUAL_SYNC,
    ACCESSIBILITY,
}

@Entity(
    tableName = "principle_rules",
    indices = [
        Index("principleId"),
        Index("kind"),
        Index("isActive"),
    ],
)
data class PrincipleRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val principleId: Long,
    val kind: String,
    val title: String,
    val note: String = "",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "detectable_rule_conditions",
    indices = [
        Index("principleRuleId"),
        Index("isEnabled"),
        Index("targetPackageName"),
    ],
)
data class DetectableRuleConditionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val principleRuleId: Long,
    val targetPackageName: String,
    val conditionType: String,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val windowStartMinuteOfDay: Int? = null,
    val windowEndMinuteOfDay: Int? = null,
    val actionType: String = DetectableRuleActionType.NOTIFY.storageValue,
    val cooldownMinutes: Int = 30,
    val isEnabled: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "detectable_rule_runtime")
data class DetectableRuleRuntimeEntity(
    @PrimaryKey val conditionId: Long,
    val currentStatus: String = DetectableRuleStatus.SAFE.storageValue,
    val currentDateKey: String = "",
    val currentObservedMs: Long = 0L,
    val currentObservedLaunchCount: Int = 0,
    val currentMessage: String = "",
    val lastEvaluatedAtEpochMs: Long = 0L,
    val lastTriggeredAtEpochMs: Long? = null,
    val lastNotifiedAtEpochMs: Long? = null,
)

@Entity(
    tableName = "detectable_rule_events",
    indices = [
        Index("principleRuleId"),
        Index("conditionId"),
        Index("createdAtEpochMs"),
        Index(value = ["conditionId", "dedupeKey"], unique = true),
    ],
)
data class DetectableRuleEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val principleRuleId: Long,
    val conditionId: Long,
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

private val PrincipleRuleKind.storageValue: String
    get() = name.lowercase()

private val DetectableRuleType.storageValue: String
    get() = name.lowercase()

private val DetectableRuleActionType.storageValue: String
    get() = name.lowercase()

private val DetectableRuleStatus.storageValue: String
    get() = name.lowercase()

private val DetectableRuleTriggerSource.storageValue: String
    get() = name.lowercase()

@Dao
interface PrincipleRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PrincipleRuleEntity): Long

    @Update
    suspend fun update(entity: PrincipleRuleEntity)

    @Delete
    suspend fun delete(entity: PrincipleRuleEntity)

    @Query("SELECT * FROM principle_rules ORDER BY principleId, sortOrder, createdAtEpochMs")
    fun observeAll(): Flow<List<PrincipleRuleEntity>>

    @Query("SELECT * FROM principle_rules WHERE principleId = :principleId ORDER BY sortOrder, createdAtEpochMs")
    fun observeByPrinciple(principleId: Long): Flow<List<PrincipleRuleEntity>>

    @Query("SELECT * FROM principle_rules WHERE principleId = :principleId ORDER BY sortOrder, createdAtEpochMs")
    suspend fun getByPrinciple(principleId: Long): List<PrincipleRuleEntity>

    @Query("SELECT * FROM principle_rules WHERE principleId = :principleId AND kind = :kind AND isActive = 1 ORDER BY sortOrder, createdAtEpochMs")
    suspend fun getActiveByKind(principleId: Long, kind: String): List<PrincipleRuleEntity>

    @Query("SELECT * FROM principle_rules WHERE id = :id")
    suspend fun getById(id: Long): PrincipleRuleEntity?

    @Query("DELETE FROM principle_rules")
    suspend fun clearAll()
}

@Dao
interface DetectableRuleConditionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DetectableRuleConditionEntity): Long

    @Update
    suspend fun update(entity: DetectableRuleConditionEntity)

    @Delete
    suspend fun delete(entity: DetectableRuleConditionEntity)

    @Query("SELECT * FROM detectable_rule_conditions ORDER BY principleRuleId, createdAtEpochMs")
    fun observeAll(): Flow<List<DetectableRuleConditionEntity>>

    @Query("SELECT * FROM detectable_rule_conditions WHERE principleRuleId = :principleRuleId ORDER BY createdAtEpochMs")
    fun observeByRule(principleRuleId: Long): Flow<List<DetectableRuleConditionEntity>>

    @Query("SELECT * FROM detectable_rule_conditions WHERE principleRuleId = :principleRuleId ORDER BY createdAtEpochMs")
    suspend fun getByRule(principleRuleId: Long): List<DetectableRuleConditionEntity>

    @Query("SELECT * FROM detectable_rule_conditions WHERE isEnabled = 1 ORDER BY createdAtEpochMs")
    suspend fun getActiveConditions(): List<DetectableRuleConditionEntity>

    @Query("SELECT * FROM detectable_rule_conditions WHERE id = :id")
    suspend fun getById(id: Long): DetectableRuleConditionEntity?

    @Query("DELETE FROM detectable_rule_conditions")
    suspend fun clearAll()
}

@Dao
interface DetectableRuleRuntimeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DetectableRuleRuntimeEntity)

    @Query("SELECT * FROM detectable_rule_runtime ORDER BY lastEvaluatedAtEpochMs DESC")
    fun observeAll(): Flow<List<DetectableRuleRuntimeEntity>>

    @Query("SELECT * FROM detectable_rule_runtime WHERE conditionId = :conditionId LIMIT 1")
    fun observeByCondition(conditionId: Long): Flow<DetectableRuleRuntimeEntity?>

    @Query("SELECT * FROM detectable_rule_runtime WHERE conditionId = :conditionId LIMIT 1")
    suspend fun getByCondition(conditionId: Long): DetectableRuleRuntimeEntity?

    @Query(
        """
        SELECT * FROM detectable_rule_runtime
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
    fun observeTopUrgent(): Flow<DetectableRuleRuntimeEntity?>

    @Query(
        """
        SELECT * FROM detectable_rule_runtime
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
    suspend fun getTopUrgent(): DetectableRuleRuntimeEntity?

    @Query("DELETE FROM detectable_rule_runtime")
    suspend fun clearAll()
}

@Dao
interface DetectableRuleEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: DetectableRuleEventEntity): Long

    @Query("SELECT * FROM detectable_rule_events WHERE dateKey = :dateKey ORDER BY createdAtEpochMs DESC")
    suspend fun getByDate(dateKey: String): List<DetectableRuleEventEntity>

    @Query(
        """
        SELECT * FROM detectable_rule_events
        WHERE createdAtEpochMs BETWEEN :startEpochMs AND :endEpochMs
        ORDER BY createdAtEpochMs DESC
        """,
    )
    suspend fun getRange(startEpochMs: Long, endEpochMs: Long): List<DetectableRuleEventEntity>

    @Query("SELECT * FROM detectable_rule_events WHERE conditionId = :conditionId ORDER BY createdAtEpochMs DESC LIMIT 1")
    suspend fun latestByCondition(conditionId: Long): DetectableRuleEventEntity?

    @Query("DELETE FROM detectable_rule_events")
    suspend fun clearAll()
}

// Legacy names kept temporarily so mid-refactor code continues to compile.
typealias PrincipleChildKind = PrincipleRuleKind
typealias GuardrailRuleType = DetectableRuleType
typealias GuardrailActionType = DetectableRuleActionType
typealias GuardrailStatus = DetectableRuleStatus
typealias GuardrailTriggerSource = DetectableRuleTriggerSource
typealias PrincipleChildEntity = PrincipleRuleEntity
typealias GuardrailRuleEntity = DetectableRuleConditionEntity
typealias GuardrailRuntimeEntity = DetectableRuleRuntimeEntity
typealias GuardrailEventEntity = DetectableRuleEventEntity
typealias PrincipleChildDao = PrincipleRuleDao
typealias GuardrailRuleDao = DetectableRuleConditionDao
typealias GuardrailRuntimeDao = DetectableRuleRuntimeDao
typealias GuardrailEventDao = DetectableRuleEventDao

val DetectableRuleConditionEntity.childId: Long
    get() = principleRuleId

val DetectableRuleConditionEntity.ruleType: String
    get() = conditionType

val DetectableRuleRuntimeEntity.ruleId: Long
    get() = conditionId

val DetectableRuleEventEntity.childId: Long
    get() = principleRuleId

val DetectableRuleEventEntity.ruleId: Long
    get() = conditionId

@Database(
    entities = [
        SnapshotEntity::class,
        SyncLogEntity::class,
        JournalEntryEntity::class,
        PrincipleEntity::class,
        PrincipleRuleEntity::class,
        DetectableRuleConditionEntity::class,
        DetectableRuleRuntimeEntity::class,
        DetectableRuleEventEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class HubDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun journalDao(): JournalDao
    abstract fun principleDao(): PrincipleDao
    abstract fun principleRuleDao(): PrincipleRuleDao
    abstract fun detectableRuleConditionDao(): DetectableRuleConditionDao
    abstract fun detectableRuleRuntimeDao(): DetectableRuleRuntimeDao
    abstract fun detectableRuleEventDao(): DetectableRuleEventDao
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

class PrincipleRuleStore(private val dao: PrincipleRuleDao) {

    fun observeAll(): Flow<List<PrincipleRuleEntity>> = dao.observeAll()

    fun observeByPrinciple(principleId: Long): Flow<List<PrincipleRuleEntity>> = dao.observeByPrinciple(principleId)

    suspend fun getByPrinciple(principleId: Long): List<PrincipleRuleEntity> = dao.getByPrinciple(principleId)

    suspend fun getById(id: Long): PrincipleRuleEntity? = dao.getById(id)

    suspend fun getActiveExperiments(principleId: Long): List<PrincipleRuleEntity> =
        dao.getActiveByKind(principleId, PrincipleRuleKind.EXPERIMENT.storageValue)

    suspend fun getActiveGuardrails(principleId: Long): List<PrincipleRuleEntity> =
        dao.getActiveByKind(principleId, PrincipleRuleKind.GUARDRAIL.storageValue)

    suspend fun addExperiment(principleId: Long, title: String, note: String = "", sortOrder: Int = 0): Long =
        add(principleId, PrincipleRuleKind.EXPERIMENT, title, note, sortOrder)

    suspend fun addGuardrail(principleId: Long, title: String, note: String = "", sortOrder: Int = 0): Long =
        add(principleId, PrincipleRuleKind.GUARDRAIL, title, note, sortOrder)

    private suspend fun add(
        principleId: Long,
        kind: PrincipleRuleKind,
        title: String,
        note: String,
        sortOrder: Int,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.upsert(
            PrincipleRuleEntity(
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

class DetectableRuleConditionStore(private val dao: DetectableRuleConditionDao) {

    fun observeAll(): Flow<List<DetectableRuleConditionEntity>> = dao.observeAll()

    fun observeByRule(principleRuleId: Long): Flow<List<DetectableRuleConditionEntity>> = dao.observeByRule(principleRuleId)

    fun observeByChild(childId: Long): Flow<List<DetectableRuleConditionEntity>> = observeByRule(childId)

    suspend fun getByRule(principleRuleId: Long): List<DetectableRuleConditionEntity> = dao.getByRule(principleRuleId)

    suspend fun getByChild(childId: Long): List<DetectableRuleConditionEntity> = getByRule(childId)

    suspend fun getActiveConditions(): List<DetectableRuleConditionEntity> = dao.getActiveConditions()

    suspend fun getActiveRules(): List<DetectableRuleConditionEntity> = getActiveConditions()

    suspend fun getById(id: Long): DetectableRuleConditionEntity? = dao.getById(id)

    suspend fun add(
        principleRuleId: Long,
        targetPackageName: String,
        ruleType: DetectableRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
        actionType: DetectableRuleActionType = DetectableRuleActionType.NOTIFY,
        cooldownMinutes: Int = 30,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.upsert(
            DetectableRuleConditionEntity(
                principleRuleId = principleRuleId,
                targetPackageName = targetPackageName,
                conditionType = ruleType.storageValue,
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
        ruleType: DetectableRuleType,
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
                conditionType = ruleType.storageValue,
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

class DetectableRuleRuntimeStore(private val dao: DetectableRuleRuntimeDao) {

    fun observeAll(): Flow<List<DetectableRuleRuntimeEntity>> = dao.observeAll()

    fun observeByCondition(conditionId: Long): Flow<DetectableRuleRuntimeEntity?> = dao.observeByCondition(conditionId)

    fun observeByRule(ruleId: Long): Flow<DetectableRuleRuntimeEntity?> = observeByCondition(ruleId)

    fun observeTopUrgent(): Flow<DetectableRuleRuntimeEntity?> = dao.observeTopUrgent()

    suspend fun getByCondition(conditionId: Long): DetectableRuleRuntimeEntity? = dao.getByCondition(conditionId)

    suspend fun getByRule(ruleId: Long): DetectableRuleRuntimeEntity? = getByCondition(ruleId)

    suspend fun getTopUrgent(): DetectableRuleRuntimeEntity? = dao.getTopUrgent()

    suspend fun upsert(entity: DetectableRuleRuntimeEntity) = dao.upsert(entity)
}

class DetectableRuleEventStore(private val dao: DetectableRuleEventDao) {

    suspend fun insertIfNew(entity: DetectableRuleEventEntity): Boolean = dao.insert(entity) != -1L

    suspend fun getByDate(dateKey: String): List<DetectableRuleEventEntity> = dao.getByDate(dateKey)

    suspend fun getRange(startEpochMs: Long, endEpochMs: Long): List<DetectableRuleEventEntity> =
        dao.getRange(startEpochMs, endEpochMs)

    suspend fun latestByCondition(conditionId: Long): DetectableRuleEventEntity? = dao.latestByCondition(conditionId)

    suspend fun latestByRule(ruleId: Long): DetectableRuleEventEntity? = latestByCondition(ruleId)
}

typealias PrincipleChildStore = PrincipleRuleStore
typealias GuardrailRuleStore = DetectableRuleConditionStore
typealias GuardrailRuntimeStore = DetectableRuleRuntimeStore
typealias GuardrailEventStore = DetectableRuleEventStore
