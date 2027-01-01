package dev.bonki.bonkiactions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.bonki.bonkiactions.data.GitHubApi
import dev.bonki.bonkiactions.data.GitHubApiException
import dev.bonki.bonkiactions.data.GitHubUser
import dev.bonki.bonkiactions.data.Repo
import dev.bonki.bonkiactions.data.RepoActions
import dev.bonki.bonkiactions.data.SettingsStore
import dev.bonki.bonkiactions.data.Workflow
import dev.bonki.bonkiactions.data.WorkflowRun
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrackerUiState(
    val usernameInput: String = "",
    val token: String = "",
    val themeMode: Int = 0,
    val loading: Boolean = false,
    val user: GitHubUser? = null,
    val repos: List<RepoActions> = emptyList(),
    val loadedRuns: Int = 0,
    val runsFetchStopped: Boolean = false,
    val error: String? = null,
    val selectedRepo: Repo? = null,
    val detailLoading: Boolean = false,
    val workflows: List<Workflow> = emptyList(),
    val runs: List<WorkflowRun> = emptyList(),
    val detailError: String? = null,
)

private const val MAX_RUNS_CHECKED = 30

class TrackerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val _state = MutableStateFlow(TrackerUiState())
    val state: StateFlow<TrackerUiState> = _state.asStateFlow()

    private var accountJob: Job? = null
    private var detailJob: Job? = null

    init {
        val saved = store.username
        _state.update { it.copy(usernameInput = saved, token = store.token, themeMode = store.themeMode) }
        if (saved.isNotBlank()) loadAccount(saved)
    }

    fun onUsernameChange(value: String) {
        _state.update { it.copy(usernameInput = value) }
    }

    fun onTokenChange(value: String) {
        _state.update { it.copy(token = value) }
    }

    fun onThemeChange(mode: Int) {
        store.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun saveToken(token: String) {
        val clean = token.trim()
        store.token = clean
        _state.update { it.copy(token = clean) }
    }

    fun submitUsername() {
        val username = _state.value.usernameInput.trim().removePrefix("@")
        if (username.isEmpty()) return
        store.username = username
        loadAccount(username)
    }

    fun refresh() {
        val login = _state.value.user?.login ?: _state.value.usernameInput.trim()
        if (login.isNotEmpty()) loadAccount(login)
    }

    fun loadAccount(rawUsername: String) {
        accountJob?.cancel()
        detailJob?.cancel()
        val username = rawUsername.trim().removePrefix("@")
        accountJob =
            viewModelScope.launch {
                _state.update {
                    it.copy(
                        loading = true,
                        error = null,
                        user = null,
                        repos = emptyList(),
                        loadedRuns = 0,
                        runsFetchStopped = false,
                        selectedRepo = null,
                    )
                }
                try {
                    val token = _state.value.token
                    val user = withContext(Dispatchers.IO) { GitHubApi.getUser(username, token) }
                    val repos = withContext(Dispatchers.IO) { GitHubApi.getRepos(user.login, token) }
                    _state.update {
                        it.copy(
                            user = user,
                            repos = repos.map { repo -> RepoActions(repo = repo) },
                            loading = false,
                        )
                    }
                    // Latest run of the most recently pushed repositories, one request each.
                    var stopped = false
                    for ((index, repo) in repos.take(MAX_RUNS_CHECKED).withIndex()) {
                        if (!isActive) return@launch
                        try {
                            val (run, total) =
                                withContext(Dispatchers.IO) { GitHubApi.getLatestRun(user.login, repo.name, token) }
                            _state.update { s ->
                                s.copy(
                                    repos =
                                        s.repos.map {
                                            if (it.repo.id == repo.id) {
                                                it.copy(latestRun = run, totalRuns = total, checked = true)
                                            } else {
                                                it
                                            }
                                        },
                                    loadedRuns = index + 1,
                                )
                            }
                        } catch (e: GitHubApiException) {
                            if (e.rateLimited) {
                                stopped = true
                                break
                            }
                            _state.update { s ->
                                s.copy(
                                    repos = s.repos.map { if (it.repo.id == repo.id) it.copy(checked = true) else it },
                                    loadedRuns = index + 1,
                                )
                            }
                        }
                    }
                    if (stopped) _state.update { it.copy(runsFetchStopped = true) }
                } catch (e: GitHubApiException) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error =
                                if (e.notFound) "No GitHub user named @$username." else e.message,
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
        _state.update {
            it.copy(
                selectedRepo = repo,
                detailLoading = true,
                workflows = emptyList(),
                runs = emptyList(),
                detailError = null,
            )
        }
        detailJob =
            viewModelScope.launch {
                try {
                    val token = _state.value.token
                    val owner = _state.value.user?.login ?: repo.fullName.substringBefore('/')
                    val (workflows, runs) =
                        withContext(Dispatchers.IO) {
                            GitHubApi.getWorkflows(owner, repo.name, token) to
                                GitHubApi.getRuns(owner, repo.name, token)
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
        _state.update { it.copy(selectedRepo = null) }
    }

    fun reloadDetail() {
        _state.value.selectedRepo?.let(::openRepo)
    }
}
