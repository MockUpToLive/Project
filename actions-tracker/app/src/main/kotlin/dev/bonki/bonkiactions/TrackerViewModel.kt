package dev.bonki.bonkiactions

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.bonki.bonkiactions.data.ActivityRun
import dev.bonki.bonkiactions.data.GitHubApi
import dev.bonki.bonkiactions.data.GitHubApiException
import dev.bonki.bonkiactions.data.GitHubUser
import dev.bonki.bonkiactions.data.Repo
import dev.bonki.bonkiactions.data.RepoActions
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.SettingsStore
import dev.bonki.bonkiactions.data.WidgetData
import dev.bonki.bonkiactions.data.WidgetSnapshot
import dev.bonki.bonkiactions.data.Workflow
import dev.bonki.bonkiactions.data.WorkflowJob
import dev.bonki.bonkiactions.data.WorkflowNotifications
import dev.bonki.bonkiactions.data.WorkflowRun
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.data.relativeTime
import dev.bonki.bonkiactions.theme.parseHexColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RepoFilter(val label: String) {
    All("All"),
    Passing("Passing"),
    Failing("Failing"),
    Active("Active"),
    NoRuns("No runs"),
}

enum class RunFilter(val label: String) {
    All("All"),
    Running("Running"),
    Passed("Passed"),
    Failed("Failed"),
}

@Immutable
data class TrackerUiState(
    val accounts: List<String> = emptyList(),
    val usernameInput: String = "",
    val newAccountInput: String = "",
    val showAddAccount: Boolean = false,
    val themeMode: Int = 0,
    val paletteId: String = "default",
    val customHex: String = "#2563EB",
    val notificationsEnabled: Boolean = false,
    val sessionLogin: String = "",
    val signedIn: Boolean = false,
    val signingIn: Boolean = false,
    val setupDone: Boolean = false,
    val loading: Boolean = false,
    val user: GitHubUser? = null,
    val repos: List<RepoActions> = emptyList(),
    val loadedRuns: Int = 0,
    val error: String? = null,
    val filter: RepoFilter = RepoFilter.All,
    val selectedRepo: Repo? = null,
    val detailLoading: Boolean = false,
    val workflows: List<Workflow> = emptyList(),
    val runs: List<WorkflowRun> = emptyList(),
    val detailError: String? = null,
    val selectedRun: WorkflowRun? = null,
    val runJobs: List<WorkflowJob> = emptyList(),
    val runLoading: Boolean = false,
    val runError: String? = null,
    val runLive: Boolean = false,
    val detailRunFilter: RunFilter = RunFilter.All,
    val activity: List<ActivityRun> = emptyList(),
    val activityLoading: Boolean = false,
    val activityError: String? = null,
    val activityFilter: RunFilter = RunFilter.All,
)

private const val MAX_RUNS_CHECKED = 30
private const val LIVE_REFRESH_MS = 8_000L

class TrackerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val _state = MutableStateFlow(TrackerUiState())
    val state: StateFlow<TrackerUiState> = _state.asStateFlow()

    private var accountJob: Job? = null
    private var detailJob: Job? = null
    private var runJob: Job? = null
    private var activityJob: Job? = null
    private var activityLoaded = false

    init {
        GitHubApi.init(app)
        GitHubApi.setSessionCookie(store.sessionCookie)
        val savedAccounts = store.accounts
        val savedUser = store.lastUsername.ifBlank { savedAccounts.firstOrNull() ?: "" }
        _state.update {
            it.copy(
                accounts = savedAccounts,
                usernameInput = savedUser,
                themeMode = store.themeMode,
                paletteId = store.paletteId,
                customHex = store.customHex,
                notificationsEnabled = store.notificationsEnabled,
                sessionLogin = store.sessionLogin,
                signedIn = store.sessionCookie.isNotBlank(),
                setupDone = store.setupDone,
            )
        }
        if (savedUser.isNotBlank()) {
            if (savedAccounts.none { it.equals(savedUser, ignoreCase = true) }) store.addAccount(savedUser)
            _state.update { it.copy(accounts = store.accounts) }
            loadAccount(savedUser)
        }
    }

    fun onUsernameChange(value: String) {
        _state.update { it.copy(usernameInput = value) }
    }

    fun onNewAccountInputChange(value: String) {
        _state.update { it.copy(newAccountInput = value) }
    }

    fun openAddAccount() {
        _state.update { it.copy(showAddAccount = true, newAccountInput = "") }
    }

    fun dismissAddAccount() {
        _state.update { it.copy(showAddAccount = false) }
    }

    fun confirmAddAccount() {
        val login = _state.value.newAccountInput.trim().removePrefix("@")
        if (login.isEmpty()) return
        addAccount(login)
    }

    /** Adds an account from the onboarding field and loads it. */
    fun submitUsername() {
        val login = _state.value.usernameInput.trim().removePrefix("@")
        if (login.isEmpty()) return
        addAccount(login)
    }

    fun addAccount(rawLogin: String) {
        val login = rawLogin.trim().removePrefix("@")
        if (login.isEmpty()) return
        store.addAccount(login)
        _state.update { it.copy(accounts = store.accounts, showAddAccount = false, usernameInput = login) }
        scheduleNotifications()
        if (activityLoaded) loadActivity()
        loadAccount(login)
    }

    fun switchAccount(login: String) {
        if (login.isBlank()) return
        store.lastUsername = login
        _state.update { it.copy(showAddAccount = false, selectedRun = null) }
        loadAccount(login)
    }

    fun removeAccount(login: String) {
        store.removeAccount(login)
        val accounts = store.accounts
        val active = _state.value.user?.login
        _state.update { it.copy(accounts = accounts, selectedRun = null, selectedRepo = null) }
        scheduleNotifications()
        if (activityLoaded) loadActivity()
        if (active.equals(login, ignoreCase = true) || accounts.none { it.equals(active, ignoreCase = true) }) {
            accountJob?.cancel()
            detailJob?.cancel()
            runJob?.cancel()
            val next = accounts.firstOrNull()
            if (next != null) {
                loadAccount(next)
            } else {
                _state.update {
                    it.copy(
                        user = null,
                        repos = emptyList(),
                        loading = false,
                        error = null,
                        usernameInput = "",
                    )
                }
            }
        }
    }

    fun onThemeChange(mode: Int) {
        store.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun onPaletteChange(id: String) {
        store.paletteId = id
        _state.update { it.copy(paletteId = id) }
    }

    /** Saves a custom hex color only when it is a valid color. */
    fun onCustomHexChange(hex: String) {
        if (parseHexColor(hex) == null) return
        val clean = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
        store.customHex = clean
        _state.update { it.copy(customHex = clean) }
    }

    /** Saves the session cookies from the in-app GitHub sign-in and reloads the account. */
    fun completeCookieSignIn(cookie: String) {
        val clean = cookie.trim()
        if (clean.isEmpty()) return
        _state.update { it.copy(signingIn = true) }
        viewModelScope.launch {
            val login =
                try {
                    withContext(Dispatchers.IO) {
                        GitHubApi.setSessionCookie(clean)
                        GitHubApi.getViewerLogin()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ""
                }
            store.sessionCookie = clean
            store.sessionLogin = login
            _state.update {
                it.copy(signedIn = true, signingIn = false, sessionLogin = login)
            }
            val current = _state.value.user?.login ?: _state.value.usernameInput.trim()
            if (current.isNotEmpty()) loadAccount(current)
        }
    }

    /** Forgets the saved GitHub session and returns to public pages. */
    fun signOutCookie() {
        store.clearSession()
        GitHubApi.setSessionCookie("")
        _state.update { it.copy(signedIn = false, signingIn = false, sessionLogin = "") }
        val current = _state.value.user?.login ?: _state.value.usernameInput.trim()
        if (current.isNotEmpty()) loadAccount(current)
    }

    /** Finishes the first-run setup, saves an optional account typed there and opens it. */
    fun completeSetup(login: String) {
        store.setupDone = true
        _state.update { it.copy(setupDone = true) }
        val name = login.trim().removePrefix("@")
        if (name.isNotEmpty()) addAccount(name)
    }

    /** Opens the setup screen again from the More tab. */
    fun reopenSetup() {
        store.setupDone = false
        _state.update { it.copy(setupDone = false) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        store.notificationsEnabled = enabled
        _state.update { it.copy(notificationsEnabled = enabled) }
        scheduleNotifications()
    }

    private fun scheduleNotifications() {
        WorkflowNotifications.schedule(getApplication(), store.notificationsEnabled && store.accounts.isNotEmpty())
    }

    fun onFilterChange(filter: RepoFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun refresh() {
        val login = _state.value.user?.login ?: _state.value.usernameInput.trim()
        if (login.isNotEmpty()) loadAccount(login)
        if (activityLoaded) loadActivity()
    }

    /** Loads the Runs and Workflows tabs once, when the user first opens them. */
    fun ensureActivityLoaded() {
        if (!activityLoaded && !_state.value.activityLoading) loadActivity()
    }

    fun onActivityFilterChange(filter: RunFilter) {
        _state.update { it.copy(activityFilter = filter) }
    }

    fun onDetailRunFilterChange(filter: RunFilter) {
        _state.update { it.copy(detailRunFilter = filter) }
    }

    /** Opens the run of a repository from the Runs or Workflows tab. */
    fun openActivityRun(item: ActivityRun) {
        detailJob?.cancel()
        runJob?.cancel()
        _state.update {
            it.copy(selectedRepo = item.repo, workflows = emptyList(), runs = emptyList(), detailError = null)
        }
        openRun(item.run)
    }

    /** Latest finished or active run of each tracked account's recent repositories, for the Runs tab. */
    fun loadActivity() {
        activityJob?.cancel()
        val accounts = _state.value.accounts
        if (accounts.isEmpty()) {
            activityLoaded = true
            _state.update { it.copy(activity = emptyList(), activityLoading = false, activityError = null) }
            return
        }
        activityJob =
            viewModelScope.launch {
                _state.update { it.copy(activityLoading = true, activityError = null) }
                val items = mutableListOf<ActivityRun>()
                var failures = 0
                for (login in accounts.take(5)) {
                    if (!isActive) return@launch
                    try {
                        val repos = withContext(Dispatchers.IO) { GitHubApi.getRepos(login) }
                        val recent = repos.take(6)
                        for ((index, repo) in recent.withIndex()) {
                            if (!isActive) return@launch
                            try {
                                val (run, _) =
                                    withContext(Dispatchers.IO) { GitHubApi.getLatestRun(login, repo.name) }
                                if (run != null) {
                                    items += ActivityRun(owner = login, repo = repo, run = run)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                failures++
                            }
                            // Update the list in groups of 3 to cut redraws during loading.
                            if ((index + 1) % 5 == 0 || index == recent.lastIndex) {
                                val sorted = items.sortedByDescending { it.run.updatedAt.ifBlank { it.run.createdAt } }
                                _state.update { it.copy(activity = sorted) }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failures++
                    }
                }
                activityLoaded = true
                _state.update {
                    it.copy(
                        activity = items.sortedByDescending { item -> item.run.updatedAt.ifBlank { item.run.createdAt } },
                        activityLoading = false,
                        activityError =
                            if (items.isEmpty() && failures > 0) {
                                "Could not load recent runs. Check your network and try again."
                            } else {
                                null
                            },
                    )
                }
            }
    }

    fun loadAccount(rawUsername: String) {
        accountJob?.cancel()
        detailJob?.cancel()
        runJob?.cancel()
        val username = rawUsername.trim().removePrefix("@")
        store.lastUsername = username
        accountJob =
            viewModelScope.launch {
                _state.update {
                    it.copy(
                        loading = true,
                        error = null,
                        user = null,
                        repos = emptyList(),
                        loadedRuns = 0,
                        selectedRepo = null,
                        selectedRun = null,
                    )
                }
                try {
                    val user = withContext(Dispatchers.IO) { GitHubApi.getUser(username) }
                    val repos = withContext(Dispatchers.IO) { GitHubApi.getRepos(user.login) }
                    _state.update {
                        it.copy(
                            user = user.copy(publicRepos = repos.size),
                            repos = repos.map { repo -> RepoActions(repo = repo) },
                            loading = false,
                        )
                    }
                    // Latest run of the most recently pushed repositories, read from their public Actions page.
                    // Results are batched in groups of 3 so the list does not redraw for every repository.
                    val checkList = repos.take(MAX_RUNS_CHECKED)
                    val results = mutableMapOf<Long, Pair<WorkflowRun?, Int>>()
                    for ((index, repo) in checkList.withIndex()) {
                        if (!isActive) return@launch
                        try {
                            results[repo.id] =
                                withContext(Dispatchers.IO) { GitHubApi.getLatestRun(user.login, repo.name) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Keep going: one repository that fails does not stop the others.
                            results[repo.id] = null to 0
                        }
                        val last = index == checkList.lastIndex
                        if ((index + 1) % 5 == 0 || last) {
                            val snapshot = results.toMap()
                            _state.update { s ->
                                s.copy(
                                    repos =
                                        s.repos.map { item ->
                                            val result = snapshot[item.repo.id]
                                            if (result != null) {
                                                item.copy(latestRun = result.first, totalRuns = result.second, checked = true)
                                            } else {
                                                item
                                            }
                                        },
                                    loadedRuns = index + 1,
                                )
                            }
                        }
                    }
                    // Share the result with the home screen widgets.
                    val current = _state.value
                    val checkedRepos = current.repos.filter { it.checked }
                    val topItem =
                        checkedRepos
                            .mapNotNull { item -> item.latestRun?.let { item to it } }
                            .maxByOrNull { it.second.updatedAt.ifBlank { it.second.createdAt } }
                    val app = getApplication<Application>()
                    WidgetData.save(
                        app,
                        WidgetSnapshot(
                            login = current.user?.login ?: user.login,
                            repos = current.repos.size,
                            passed = checkedRepos.count { it.latestRun?.state == RunState.Success },
                            failed = checkedRepos.count { it.latestRun?.state == RunState.Failure },
                            active =
                                checkedRepos.count {
                                    it.latestRun?.state == RunState.Running || it.latestRun?.state == RunState.Queued
                                },
                            latestRepo = topItem?.first?.repo?.name.orEmpty(),
                            latestRun = topItem?.second?.name.orEmpty(),
                            latestState = topItem?.second?.state?.label.orEmpty(),
                            latestWhen =
                                relativeTime(
                                    topItem?.second?.updatedAt?.ifBlank { topItem.second.createdAt.orEmpty() },
                                ),
                            accountCount = current.accounts.size,
                        ),
                    )
                    WidgetData.updateWidgets(app)
                } catch (e: GitHubApiException) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = if (e.notFound) "No GitHub user named @$username." else e.message,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update { it.copy(loading = false, error = "Could not load the account. Try again.") }
                }
            }
    }

    fun openRepo(repo: Repo) {
        detailJob?.cancel()
        runJob?.cancel()
        _state.update {
            it.copy(
                selectedRepo = repo,
                selectedRun = null,
                detailRunFilter = RunFilter.All,
                detailLoading = true,
                workflows = emptyList(),
                runs = emptyList(),
                detailError = null,
            )
        }
        detailJob =
            viewModelScope.launch {
                try {
                    val owner = repo.fullName.substringBefore('/').ifBlank { _state.value.user?.login.orEmpty() }
                    val (workflows, runs) =
                        withContext(Dispatchers.IO) {
                            GitHubApi.getWorkflows(owner, repo.name) to GitHubApi.getRuns(owner, repo.name)
                        }
                    _state.update { it.copy(detailLoading = false, workflows = workflows, runs = runs) }
                } catch (e: GitHubApiException) {
                    _state.update { it.copy(detailLoading = false, detailError = e.message ?: "GitHub error.") }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update {
                        it.copy(detailLoading = false, detailError = "Could not load workflows. Try again.")
                    }
                }
            }
    }

    fun closeRepo() {
        detailJob?.cancel()
        runJob?.cancel()
        _state.update { it.copy(selectedRepo = null, selectedRun = null) }
    }

    fun reloadDetail() {
        _state.value.selectedRepo?.let(::openRepo)
    }

    /** Opens a run in the app and follows it live until it finishes. */
    fun openRun(run: WorkflowRun) {
        runJob?.cancel()
        val repo = _state.value.selectedRepo ?: return
        val owner = repo.fullName.substringBefore('/').ifBlank { _state.value.user?.login.orEmpty() }
        _state.update {
            it.copy(
                selectedRun = run,
                runJobs = emptyList(),
                runLoading = true,
                runError = null,
                runLive = !run.isFinished,
            )
        }
        runJob =
            viewModelScope.launch {
                var first = true
                while (isActive) {
                    try {
                        val (fresh, jobs) =
                            withContext(Dispatchers.IO) {
                                GitHubApi.getRunDetail(owner, repo.name, run)
                            }
                        _state.update {
                            it.copy(
                                selectedRun = fresh,
                                runJobs = jobs,
                                runLoading = false,
                                runError = null,
                                runLive = !fresh.isFinished,
                            )
                        }
                        // Also refresh the list's copy of this run so the detail screen stays in step.
                        _state.update { s ->
                            s.copy(
                                runs = s.runs.map { if (it.id == fresh.id) fresh else it },
                                repos =
                                    s.repos.map { item ->
                                        if (item.latestRun?.id == fresh.id) {
                                            item.copy(latestRun = fresh, checked = true)
                                        } else {
                                            item
                                        }
                                    },
                            )
                        }
                        first = false
                        if (fresh.isFinished) break
                        delay(LIVE_REFRESH_MS)
                    } catch (e: GitHubApiException) {
                        _state.update {
                            it.copy(
                                runLoading = false,
                                runLive = false,
                                runError = if (first) (e.message ?: "GitHub error.") else null,
                            )
                        }
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _state.update {
                            it.copy(
                                runLoading = false,
                                runLive = false,
                                runError = if (first) "Could not load this run. Try again." else null,
                            )
                        }
                        break
                    }
                }
            }
    }

    fun reloadRun() {
        _state.value.selectedRun?.let(::openRun)
    }

    fun closeRun() {
        runJob?.cancel()
        _state.update { it.copy(selectedRun = null, runJobs = emptyList(), runError = null, runLive = false) }
    }
}
