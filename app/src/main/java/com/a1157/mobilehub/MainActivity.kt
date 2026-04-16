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
                    onSyncNow = viewModel::syncNow,
                    onRefreshScreenEvents = viewModel::refreshTodayScreenEvents,
                    onRefreshModule = viewModel::refreshModule,
                    onTestAi = viewModel::testAiConnection,
                    onTestGithub = viewModel::testGithubConnection,
                    onSaveJournal = viewModel::saveJournalEntry,
                    onExportJournal = viewModel::exportJournalMarkdown,
                    onAddPrinciple = viewModel::addPrinciple,
                    onUpdatePrinciple = viewModel::updatePrinciple,
                    onDeletePrinciple = viewModel::deletePrinciple,
                    onTogglePrinciple = viewModel::togglePrinciple,
                    onRefreshBilibili = viewModel::refreshBilibili,
                    onOpenUsageAccess = {
                        startActivity(viewModel.createUsageSettingsIntent())
                    },
                )
            }
        }
    }
}
