package dev.bonki.bonkiactions

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bonki.bonkiactions.theme.BonkiActionsTheme
import dev.bonki.bonkiactions.ui.CookieLoginScreen
import dev.bonki.bonkiactions.ui.HomeScreen
import dev.bonki.bonkiactions.ui.RepoDetailScreen
import dev.bonki.bonkiactions.ui.RunDetailScreen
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
                var showLogin by rememberSaveable { mutableStateOf(false) }
                val permissionLauncher =
                    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                        if (granted) viewModel.setNotificationsEnabled(true)
                    }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val selectedRun = state.selectedRun
                    val selectedRepo = state.selectedRepo
                    val owner = state.user?.login ?: selectedRepo?.fullName?.substringBefore('/') ?: ""

                    when {
                        showLogin -> {
                            CookieLoginScreen(
                                onDone = { cookie ->
                                    showLogin = false
                                    viewModel.completeCookieSignIn(cookie)
                                },
                                onCancel = { showLogin = false },
                            )
                        }
                        selectedRun != null && selectedRepo != null -> {
                            RunDetailScreen(
                                owner = owner,
                                repoName = selectedRepo.name,
                                run = selectedRun,
                                state = state,
                                onBack = viewModel::closeRun,
                                onRetry = viewModel::reloadRun,
                            )
                            BackHandler(onBack = viewModel::closeRun)
                        }
                        selectedRepo != null -> {
                            RepoDetailScreen(
                                repo = selectedRepo,
                                state = state,
                                onBack = viewModel::closeRepo,
                                onRetry = viewModel::reloadDetail,
                                onOpenRun = viewModel::openRun,
                            )
                            BackHandler(onBack = viewModel::closeRepo)
                        }
                        else -> {
                            HomeScreen(
                                state = state,
                                onUsernameChange = viewModel::onUsernameChange,
                                onSubmit = viewModel::submitUsername,
                                onRefresh = viewModel::refresh,
                                onOpenRepo = viewModel::openRepo,
                                onOpenSettings = { showSettings = true },
                                onSwitchAccount = viewModel::switchAccount,
                                onAddAccount = viewModel::openAddAccount,
                                onNewAccountInputChange = viewModel::onNewAccountInputChange,
                                onConfirmAddAccount = viewModel::confirmAddAccount,
                                onDismissAddAccount = viewModel::dismissAddAccount,
                                onFilterChange = viewModel::onFilterChange,
                            )
                        }
                    }
                }

                if (showSettings) {
                    SettingsSheet(
                        state = state,
                        onThemeChange = viewModel::onThemeChange,
                        onNotificationsChange = { enabled ->
                            val needsPermission =
                                enabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                                    PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setNotificationsEnabled(enabled)
                            }
                        },
                        onRemoveAccount = viewModel::removeAccount,
                        onSignIn = {
                            showSettings = false
                            showLogin = true
                        },
                        onSignOut = viewModel::signOutCookie,
                        onDone = { showSettings = false },
                        onDismiss = { showSettings = false },
                    )
                }
            }
        }
    }
}
