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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bonki.bonkiactions.theme.BonkiActionsTheme
import dev.bonki.bonkiactions.theme.resolveColorScheme
import dev.bonki.bonkiactions.ui.AboutAppScreen
import dev.bonki.bonkiactions.ui.AppBottomBar
import dev.bonki.bonkiactions.ui.CookieLoginScreen
import dev.bonki.bonkiactions.ui.HomeScreen
import dev.bonki.bonkiactions.ui.MoreTabScreen
import dev.bonki.bonkiactions.ui.RepoDetailScreen
import dev.bonki.bonkiactions.ui.RunDetailScreen
import dev.bonki.bonkiactions.ui.RunsTabScreen
import dev.bonki.bonkiactions.ui.SetupScreen
import dev.bonki.bonkiactions.ui.UpdateScreen
import dev.bonki.bonkiactions.ui.WorkflowsTabScreen

private const val TAB_REPOS = 0
private const val TAB_RUNS = 1
private const val TAB_WORKFLOWS = 2

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TrackerViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val pitchBlack = state.themeMode == 3
            val dark =
                when (state.themeMode) {
                    1 -> false
                    2, 3 -> true
                    else -> isSystemInDarkTheme()
                }
            val scheme =
                resolveColorScheme(
                    context = this@MainActivity,
                    paletteId = state.paletteId,
                    customHex = state.customHex,
                    dark = dark,
                    pitchBlack = pitchBlack,
                )
            BonkiActionsTheme(darkTheme = dark, pitchBlack = pitchBlack, colorScheme = scheme) {
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as Activity).window
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = !dark
                        controller.isAppearanceLightNavigationBars = !dark
                    }
                }
                var tab by rememberSaveable { mutableStateOf(TAB_REPOS) }
                var showLogin by rememberSaveable { mutableStateOf(false) }
                var showAbout by rememberSaveable { mutableStateOf(false) }
                var showUpdate by rememberSaveable { mutableStateOf(false) }
                val permissionLauncher =
                    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                        if (granted) viewModel.setNotificationsEnabled(true)
                    }

                // The Runs and Workflows tabs load data the first time they open.
                LaunchedEffect(tab, state.accounts) {
                    if (tab == TAB_RUNS || tab == TAB_WORKFLOWS) viewModel.ensureActivityLoaded()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val selectedRun = state.selectedRun
                    val selectedRepo = state.selectedRepo
                    val owner =
                        selectedRepo?.fullName?.substringBefore('/')?.takeIf { it.isNotBlank() }
                            ?: state.user?.login
                            ?: ""

                    when {
                        !state.setupDone -> {
                            SetupScreen(
                                initialUsername = state.usernameInput,
                                onFinish = viewModel::completeSetup,
                            )
                        }
                        showAbout -> {
                            AboutAppScreen(
                                onBack = { showAbout = false },
                                onOpenSetup = {
                                    showAbout = false
                                    viewModel.reopenSetup()
                                },
                            )
                        }
                        showUpdate -> {
                            UpdateScreen(onBack = { showUpdate = false })
                        }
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
                                onRunFilterChange = viewModel::onDetailRunFilterChange,
                            )
                            BackHandler(onBack = viewModel::closeRepo)
                        }
                        else -> {
                            val motion = MaterialTheme.motionScheme
                            val spatial = motion.defaultSpatialSpec<IntOffset>()
                            val effects = motion.defaultEffectsSpec<Float>()
                            Box(modifier = Modifier.fillMaxSize()) {
                                AnimatedContent(
                                    targetState = tab,
                                    transitionSpec = {
                                        val forward = targetState > initialState
                                        if (forward) {
                                            (slideInHorizontally(spatial) { it / 6 } + fadeIn(effects)) togetherWith
                                                (slideOutHorizontally(spatial) { -it / 6 } + fadeOut(effects))
                                        } else {
                                            (slideInHorizontally(spatial) { -it / 6 } + fadeIn(effects)) togetherWith
                                                (slideOutHorizontally(spatial) { it / 6 } + fadeOut(effects))
                                        }
                                    },
                                    label = "tab",
                                ) { currentTab ->
                                    when (currentTab) {
                                        TAB_RUNS -> {
                                            RunsTabScreen(
                                                state = state,
                                                bottomBar = {},
                                                onRefresh = viewModel::refresh,
                                                onFilterChange = viewModel::onActivityFilterChange,
                                                onOpenRun = viewModel::openActivityRun,
                                            )
                                        }
                                        TAB_WORKFLOWS -> {
                                            WorkflowsTabScreen(
                                                state = state,
                                                bottomBar = {},
                                                onRefresh = viewModel::refresh,
                                                onOpenRepo = viewModel::openRepo,
                                            )
                                        }
                                        3 -> {
                                            MoreTabScreen(
                                                state = state,
                                                bottomBar = {},
                                                onThemeChange = viewModel::onThemeChange,
                                                onNotificationsChange = { enabled ->
                                                    val needsPermission =
                                                        enabled &&
                                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                            ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) !=
                                                            PackageManager.PERMISSION_GRANTED
                                                    if (needsPermission) {
                                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        viewModel.setNotificationsEnabled(enabled)
                                                    }
                                                },
                                                onRemoveAccount = viewModel::removeAccount,
                                                onSignIn = { showLogin = true },
                                                onSignOut = viewModel::signOutCookie,
                                                onOpenAbout = { showAbout = true },
                                                onOpenSetup = viewModel::reopenSetup,
                                                onPaletteChange = viewModel::onPaletteChange,
                                                onCustomHexChange = viewModel::onCustomHexChange,
                                                onOpenUpdate = { showUpdate = true },
                                            )
                                        }
                                        else -> {
                                            HomeScreen(
                                                state = state,
                                                onUsernameChange = viewModel::onUsernameChange,
                                                onSubmit = viewModel::submitUsername,
                                                onRefresh = viewModel::refresh,
                                                onOpenRepo = viewModel::openRepo,
                                                onOpenSettings = { tab = 3 },
                                                onSwitchAccount = viewModel::switchAccount,
                                                onAddAccount = viewModel::openAddAccount,
                                                onNewAccountInputChange = viewModel::onNewAccountInputChange,
                                                onConfirmAddAccount = viewModel::confirmAddAccount,
                                                onDismissAddAccount = viewModel::dismissAddAccount,
                                                onFilterChange = viewModel::onFilterChange,
                                                bottomBar = {},
                                            )
                                        }
                                    }
                                }
                                AppBottomBar(
                                    selected = tab,
                                    onSelect = { tab = it },
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
