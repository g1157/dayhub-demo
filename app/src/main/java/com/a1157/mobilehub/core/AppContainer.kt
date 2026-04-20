package com.a1157.mobilehub.core

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.a1157.mobilehub.widget.HubWidgetUpdater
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

    private val migration4To5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `principle_children` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `principleId` INTEGER NOT NULL,
                    `kind` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `note` TEXT NOT NULL DEFAULT '',
                    `sortOrder` INTEGER NOT NULL DEFAULT 0,
                    `isActive` INTEGER NOT NULL DEFAULT 1,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    `updatedAtEpochMs` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_children_principleId` ON `principle_children` (`principleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_children_kind` ON `principle_children` (`kind`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_children_isActive` ON `principle_children` (`isActive`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `guardrail_rules` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `childId` INTEGER NOT NULL,
                    `targetPackageName` TEXT NOT NULL,
                    `ruleType` TEXT NOT NULL,
                    `thresholdMs` INTEGER,
                    `thresholdLaunchCount` INTEGER,
                    `windowStartMinuteOfDay` INTEGER,
                    `windowEndMinuteOfDay` INTEGER,
                    `actionType` TEXT NOT NULL DEFAULT 'notify',
                    `cooldownMinutes` INTEGER NOT NULL DEFAULT 30,
                    `isEnabled` INTEGER NOT NULL DEFAULT 1,
                    `createdAtEpochMs` INTEGER NOT NULL,
                    `updatedAtEpochMs` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_rules_childId` ON `guardrail_rules` (`childId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_rules_isEnabled` ON `guardrail_rules` (`isEnabled`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_rules_targetPackageName` ON `guardrail_rules` (`targetPackageName`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `guardrail_runtime` (
                    `ruleId` INTEGER PRIMARY KEY NOT NULL,
                    `currentStatus` TEXT NOT NULL DEFAULT 'safe',
                    `currentDateKey` TEXT NOT NULL DEFAULT '',
                    `currentObservedMs` INTEGER NOT NULL DEFAULT 0,
                    `currentObservedLaunchCount` INTEGER NOT NULL DEFAULT 0,
                    `currentMessage` TEXT NOT NULL DEFAULT '',
                    `lastEvaluatedAtEpochMs` INTEGER NOT NULL DEFAULT 0,
                    `lastTriggeredAtEpochMs` INTEGER,
                    `lastNotifiedAtEpochMs` INTEGER
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `guardrail_events` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `childId` INTEGER NOT NULL,
                    `ruleId` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `triggerSource` TEXT NOT NULL,
                    `packageName` TEXT NOT NULL,
                    `dateKey` TEXT NOT NULL,
                    `windowStartEpochMs` INTEGER NOT NULL,
                    `windowEndEpochMs` INTEGER NOT NULL,
                    `observedMs` INTEGER NOT NULL DEFAULT 0,
                    `observedLaunchCount` INTEGER NOT NULL DEFAULT 0,
                    `thresholdMs` INTEGER,
                    `thresholdLaunchCount` INTEGER,
                    `message` TEXT NOT NULL,
                    `dedupeKey` TEXT NOT NULL,
                    `createdAtEpochMs` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_events_childId` ON `guardrail_events` (`childId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_events_ruleId` ON `guardrail_events` (`ruleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_guardrail_events_createdAtEpochMs` ON `guardrail_events` (`createdAtEpochMs`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_guardrail_events_ruleId_dedupeKey` ON `guardrail_events` (`ruleId`, `dedupeKey`)")
        }
    }

    private val database = Room.databaseBuilder(
        appContext,
        HubDatabase::class.java,
        "mobile-hub.db",
    )
        .addMigrations(migration2To3, migration3To4, migration4To5)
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
    val principleChildStore = PrincipleChildStore(database.principleChildDao())
    val guardrailRuleStore = GuardrailRuleStore(database.guardrailRuleDao())
    val guardrailRuntimeStore = GuardrailRuntimeStore(database.guardrailRuntimeDao())
    val guardrailEventStore = GuardrailEventStore(database.guardrailEventDao())
    val courseStore = CourseStore(appContext, json)
    val usageStatsRepository = UsageStatsRepository(appContext)
    val healthRepository = HealthRepository(appContext)
    private val guardrailNotifier = GuardrailNotifier(appContext)
    private val httpClient = JsonHttpClient(okHttpClient, json)

    private val readwiseRepository = ReadwiseRepository(httpClient)
    private val maimemoRepository = MaimemoRepository(httpClient)
    private val cliProxyRepository = CliProxyMonitorRepository(httpClient)
    private val aiRepository = OpenAiCompatibleRepository(httpClient, json)
    private val telegramRepository = TelegramRepository(httpClient)
    private val githubRepository = GithubRepository(httpClient)
    private val bilibiliRepository = BilibiliRepository(okHttpClient, json)

    val syncScheduler = SyncScheduler(appContext)
    val guardrailScheduler = GuardrailScheduler(appContext)
    val bilibiliRepo: BilibiliRepository get() = bilibiliRepository
    val guardrailEngine = GuardrailEngine(
        usageStatsRepository = usageStatsRepository,
        principleStore = principleStore,
        principleChildStore = principleChildStore,
        guardrailRuleStore = guardrailRuleStore,
        guardrailRuntimeStore = guardrailRuntimeStore,
        guardrailEventStore = guardrailEventStore,
        notifier = guardrailNotifier,
        onStateChanged = { HubWidgetUpdater.updateAll(appContext) },
    )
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
        guardrailScheduler.schedule()
    }
}
