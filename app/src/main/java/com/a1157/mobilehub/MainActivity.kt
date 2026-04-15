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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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
                    onRefreshModule = viewModel::refreshModule,
                    onTestAi = viewModel::testAiConnection,
                    onTestGithub = viewModel::testGithubConnection,
                    onSaveJournal = viewModel::saveJournalEntry,
                    onExportJournal = {
                        lifecycleScope.launch {
                            val markdown = viewModel.exportJournalMarkdown()
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(android.content.Intent.EXTRA_TEXT, markdown)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Life Hub 日记导出")
                            }
                            startActivity(android.content.Intent.createChooser(intent, "导出日记"))
                        }
                    },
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
