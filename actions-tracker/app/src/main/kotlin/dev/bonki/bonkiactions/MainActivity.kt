package dev.bonki.bonkiactions

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bonki.bonkiactions.theme.BonkiActionsTheme
import dev.bonki.bonkiactions.ui.HomeScreen
import dev.bonki.bonkiactions.ui.RepoDetailScreen
import dev.bonki.bonkiactions.ui.SettingsSheet

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TrackerViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val dark =
                when (state.themeMode) {
                    1 -> false
                    2 -> true
                    else -> isSystemInDarkTheme()
                }
            BonkiActionsTheme(darkTheme = dark) {
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as Activity).window
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = !dark
                        controller.isAppearanceLightNavigationBars = !dark
                    }
                }
                var showSettings by rememberSaveable { mutableStateOf(false) }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val selected = state.selectedRepo
                    if (selected == null) {
                        HomeScreen(
                            state = state,
                            onUsernameChange = viewModel::onUsernameChange,
                            onSubmit = viewModel::submitUsername,
                            onRefresh = viewModel::refresh,
                            onOpenRepo = viewModel::openRepo,
                            onOpenSettings = { showSettings = true },
                        )
                    } else {
                        RepoDetailScreen(
                            repo = selected,
                            state = state,
                            onBack = viewModel::closeRepo,
                            onRetry = viewModel::reloadDetail,
                        )
                        BackHandler(onBack = viewModel::closeRepo)
                    }
                }

                if (showSettings) {
                    SettingsSheet(
                        state = state,
                        onTokenChange = viewModel::onTokenChange,
                        onThemeChange = viewModel::onThemeChange,
                        onSave = {
                            viewModel.saveToken(state.token)
                            showSettings = false
                        },
                        onDismiss = { showSettings = false },
                    )
                }
            }
        }
    }
}
