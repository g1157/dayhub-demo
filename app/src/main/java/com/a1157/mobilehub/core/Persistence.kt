package com.a1157.mobilehub.core

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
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

@Database(
    entities = [
        SnapshotEntity::class,
        SyncLogEntity::class,
        JournalEntryEntity::class,
        PrincipleEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class HubDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun journalDao(): JournalDao
    abstract fun principleDao(): PrincipleDao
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

    suspend fun getByCategory(category: String): List<PrincipleEntity> = dao.getByCategory(category)
}
