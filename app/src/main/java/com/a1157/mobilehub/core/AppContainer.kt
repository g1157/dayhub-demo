package com.a1157.mobilehub.core

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

@OptIn(ExperimentalSerializationApi::class)
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        prettyPrint = true
    }

    private val logger = HttpLoggingInterceptor().apply {
        level = if (com.a1157.mobilehub.BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(logger)
        .build()

    private val migration2To3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN smallJoy TEXT NOT NULL DEFAULT ''")
        }
    }

    private val migration3To4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN thoughts TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE principles SET category = 'insight' WHERE category = 'thought'")
        }
    }

    private val database = Room.databaseBuilder(
        appContext,
        HubDatabase::class.java,
        "mobile-hub.db",
    )
        .addMigrations(migration2To3, migration3To4)
        // If a developer ran an older pre-v2 schema locally, allow destructive migration for those versions.
        .fallbackToDestructiveMigrationFrom(1)
        .build()

    val settingsStore = SecureSettingsStore(appContext, json)
    val snapshotStore = SnapshotStore(
        snapshotDao = database.snapshotDao(),
        syncLogDao = database.syncLogDao(),
        json = json,
    )
    val imageStorage = ImageStorage(appContext)
    val journalStore = JournalStore(database.journalDao())
    val principleStore = PrincipleStore(database.principleDao())
    val usageStatsRepository = UsageStatsRepository(appContext)
    val healthRepository = HealthRepository(appContext)
    private val httpClient = JsonHttpClient(okHttpClient, json)

    private val readwiseRepository = ReadwiseRepository(httpClient)
    private val maimemoRepository = MaimemoRepository(httpClient)
    private val cliProxyRepository = CliProxyMonitorRepository(httpClient)
    private val aiRepository = OpenAiCompatibleRepository(httpClient, json)
    private val telegramRepository = TelegramRepository(httpClient)
    private val githubRepository = GithubRepository(httpClient)
    private val bilibiliRepository = BilibiliRepository(okHttpClient, json)

    val syncScheduler = SyncScheduler(appContext)
    val bilibiliRepo: BilibiliRepository get() = bilibiliRepository
    val syncCoordinator = SyncCoordinator(
        settingsStore = settingsStore,
        snapshotStore = snapshotStore,
        usageStatsRepository = usageStatsRepository,
        readwiseRepository = readwiseRepository,
        maimemoRepository = maimemoRepository,
        cliProxyRepository = cliProxyRepository,
        aiRepository = aiRepository,
        telegramRepository = telegramRepository,
        githubRepository = githubRepository,
        journalStore = journalStore,
        principleStore = principleStore,
        bilibiliRepository = bilibiliRepository,
    )

    init {
        syncScheduler.schedule(settingsStore.current())
    }
}
