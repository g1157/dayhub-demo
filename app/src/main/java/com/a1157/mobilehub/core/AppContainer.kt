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

    private val migration5To6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `principle_rules` (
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_rules_principleId` ON `principle_rules` (`principleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_rules_kind` ON `principle_rules` (`kind`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_principle_rules_isActive` ON `principle_rules` (`isActive`)")
            db.execSQL(
                """
                INSERT INTO `principle_rules` (`id`, `principleId`, `kind`, `title`, `note`, `sortOrder`, `isActive`, `createdAtEpochMs`, `updatedAtEpochMs`)
                SELECT `id`, `principleId`, `kind`, `title`, `note`, `sortOrder`, `isActive`, `createdAtEpochMs`, `updatedAtEpochMs`
                FROM `principle_children`
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `detectable_rule_conditions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `principleRuleId` INTEGER NOT NULL,
                    `targetPackageName` TEXT NOT NULL,
                    `conditionType` TEXT NOT NULL,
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_conditions_principleRuleId` ON `detectable_rule_conditions` (`principleRuleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_conditions_isEnabled` ON `detectable_rule_conditions` (`isEnabled`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_conditions_targetPackageName` ON `detectable_rule_conditions` (`targetPackageName`)")
            db.execSQL(
                """
                INSERT INTO `detectable_rule_conditions` (`id`, `principleRuleId`, `targetPackageName`, `conditionType`, `thresholdMs`, `thresholdLaunchCount`, `windowStartMinuteOfDay`, `windowEndMinuteOfDay`, `actionType`, `cooldownMinutes`, `isEnabled`, `createdAtEpochMs`, `updatedAtEpochMs`)
                SELECT `id`, `childId`, `targetPackageName`, `ruleType`, `thresholdMs`, `thresholdLaunchCount`, `windowStartMinuteOfDay`, `windowEndMinuteOfDay`, `actionType`, `cooldownMinutes`, `isEnabled`, `createdAtEpochMs`, `updatedAtEpochMs`
                FROM `guardrail_rules`
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `detectable_rule_runtime` (
                    `conditionId` INTEGER PRIMARY KEY NOT NULL,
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
                INSERT INTO `detectable_rule_runtime` (`conditionId`, `currentStatus`, `currentDateKey`, `currentObservedMs`, `currentObservedLaunchCount`, `currentMessage`, `lastEvaluatedAtEpochMs`, `lastTriggeredAtEpochMs`, `lastNotifiedAtEpochMs`)
                SELECT `ruleId`, `currentStatus`, `currentDateKey`, `currentObservedMs`, `currentObservedLaunchCount`, `currentMessage`, `lastEvaluatedAtEpochMs`, `lastTriggeredAtEpochMs`, `lastNotifiedAtEpochMs`
                FROM `guardrail_runtime`
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `detectable_rule_events` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `principleRuleId` INTEGER NOT NULL,
                    `conditionId` INTEGER NOT NULL,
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_events_principleRuleId` ON `detectable_rule_events` (`principleRuleId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_events_conditionId` ON `detectable_rule_events` (`conditionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detectable_rule_events_createdAtEpochMs` ON `detectable_rule_events` (`createdAtEpochMs`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_detectable_rule_events_conditionId_dedupeKey` ON `detectable_rule_events` (`conditionId`, `dedupeKey`)")
            db.execSQL(
                """
                INSERT INTO `detectable_rule_events` (`id`, `principleRuleId`, `conditionId`, `status`, `triggerSource`, `packageName`, `dateKey`, `windowStartEpochMs`, `windowEndEpochMs`, `observedMs`, `observedLaunchCount`, `thresholdMs`, `thresholdLaunchCount`, `message`, `dedupeKey`, `createdAtEpochMs`)
                SELECT `id`, `childId`, `ruleId`, `status`, `triggerSource`, `packageName`, `dateKey`, `windowStartEpochMs`, `windowEndEpochMs`, `observedMs`, `observedLaunchCount`, `thresholdMs`, `thresholdLaunchCount`, `message`, `dedupeKey`, `createdAtEpochMs`
                FROM `guardrail_events`
                """.trimIndent(),
            )

            db.execSQL("DROP TABLE `guardrail_events`")
            db.execSQL("DROP TABLE `guardrail_runtime`")
            db.execSQL("DROP TABLE `guardrail_rules`")
            db.execSQL("DROP TABLE `principle_children`")
        }
    }

    internal val database = Room.databaseBuilder(
        appContext,
        HubDatabase::class.java,
        "mobile-hub.db",
    )
        .addMigrations(migration2To3, migration3To4, migration4To5, migration5To6)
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
    val principleRuleStore = PrincipleRuleStore(database.principleRuleDao())
    val detectableRuleConditionStore = DetectableRuleConditionStore(database.detectableRuleConditionDao())
    val detectableRuleRuntimeStore = DetectableRuleRuntimeStore(database.detectableRuleRuntimeDao())
    val detectableRuleEventStore = DetectableRuleEventStore(database.detectableRuleEventDao())
    val principleChildStore: PrincipleChildStore get() = principleRuleStore
    val guardrailRuleStore: GuardrailRuleStore get() = detectableRuleConditionStore
    val guardrailRuntimeStore: GuardrailRuntimeStore get() = detectableRuleRuntimeStore
    val guardrailEventStore: GuardrailEventStore get() = detectableRuleEventStore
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
    private val webDavRepository = WebDavRepository(okHttpClient)

    val syncScheduler = SyncScheduler(appContext)
    val guardrailScheduler = GuardrailScheduler(appContext)
    internal val webDavBackupScheduler = WebDavBackupScheduler(appContext)
    val bilibiliRepo: BilibiliRepository get() = bilibiliRepository
    internal val webDavBackupManager = WebDavBackupManager(
        json = json,
        database = database,
        settingsStore = settingsStore,
        journalStore = journalStore,
        principleStore = principleStore,
        principleRuleStore = principleRuleStore,
        detectableRuleConditionStore = detectableRuleConditionStore,
        detectableRuleRuntimeStore = detectableRuleRuntimeStore,
        detectableRuleEventStore = detectableRuleEventStore,
        imageStorage = imageStorage,
        webDavRepository = webDavRepository,
    )
    val guardrailEngine = GuardrailEngine(
        usageStatsRepository = usageStatsRepository,
        principleStore = principleStore,
        principleRuleStore = principleRuleStore,
        detectableRuleConditionStore = detectableRuleConditionStore,
        detectableRuleRuntimeStore = detectableRuleRuntimeStore,
        detectableRuleEventStore = detectableRuleEventStore,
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
        val settings = settingsStore.current()
        syncScheduler.schedule(settings)
        webDavBackupScheduler.schedule(settings)
        guardrailScheduler.schedule()
    }
}
