package com.a1157.mobilehub.core

import android.content.Context
import androidx.room.Room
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

    private val database = Room.databaseBuilder(
        appContext,
        HubDatabase::class.java,
        "mobile-hub.db",
    ).fallbackToDestructiveMigration().build()

    val settingsStore = SecureSettingsStore(appContext, json)
    val snapshotStore = SnapshotStore(
        snapshotDao = database.snapshotDao(),
        syncLogDao = database.syncLogDao(),
        json = json,
    )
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
