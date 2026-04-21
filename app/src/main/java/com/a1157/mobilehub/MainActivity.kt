package com.a1157.mobilehub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.a1157.mobilehub.ui.HubViewModel
import com.a1157.mobilehub.ui.MobileHubApp
import com.a1157.mobilehub.ui.theme.HubTheme

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<HubViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            HubTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshUsageAccess()
                            viewModel.refreshTodayScreenEvents()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                MobileHubApp(
                    uiState = uiState,
                    onSaveSettings = viewModel::saveSettings,
                    onTestWebDav = viewModel::testWebDavConnection,
                    onListRecentWebDavBackups = viewModel::listRecentWebDavBackups,
                    onBackupToWebDav = viewModel::backupToWebDav,
                    onRestoreLatestWebDavBackup = viewModel::restoreLatestWebDavBackup,
                    onImportCourseSchedule = viewModel::importCourseSchedule,
                    onImportExperimentalWhuSchedule = viewModel::importExperimentalWhuSchedule,
                    onClearCourseSchedule = viewModel::clearCourseSchedule,
                    onSyncNow = viewModel::syncNow,
                    onRefreshScreenEvents = viewModel::refreshTodayScreenEvents,
                    onRefreshModule = viewModel::refreshModule,
                    onTestAi = viewModel::testAiConnection,
                    onTestGithub = viewModel::testGithubConnection,
                    onSaveJournal = viewModel::saveJournalEntry,
                    onExportJournal = viewModel::exportJournalMarkdown,
                    onPickJournalImage = viewModel::importJournalImage,
                    onCleanupOrphanJournalImage = viewModel::cleanupOrphanJournalImage,
                    onAddPrinciple = viewModel::addPrinciple,
                    onUpdatePrinciple = viewModel::updatePrinciple,
                    onDeletePrinciple = viewModel::deletePrinciple,
                    onTogglePrinciple = viewModel::togglePrinciple,
                    onAddPrincipleRule = viewModel::addPrincipleRule,
                    onUpdatePrincipleRule = viewModel::updatePrincipleRule,
                    onDeletePrincipleRule = viewModel::deletePrincipleRule,
                    onTogglePrincipleRule = viewModel::togglePrincipleRule,
                    onAddDetectableRuleCondition = viewModel::addDetectableRuleCondition,
                    onUpdateDetectableRuleCondition = viewModel::updateDetectableRuleCondition,
                    onDeleteDetectableRuleCondition = viewModel::deleteDetectableRuleCondition,
                    onToggleDetectableRuleCondition = viewModel::toggleDetectableRuleCondition,
                    onRunDetectableRuleCheck = viewModel::runDetectableRuleCheckNow,
                    onRefreshBilibili = viewModel::refreshBilibili,
                    onOpenUsageAccess = {
                        startActivity(viewModel.createUsageSettingsIntent())
                    },
                )
            }
        }
    }
}
