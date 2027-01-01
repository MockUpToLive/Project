package dev.bonki.bonkiactions.data

/** What a workflow run is doing now, or how it ended. */
enum class RunState {
    Success,
    Failure,
    Running,
    Queued,
    Cancelled,
    Skipped,
    Unknown,
}

fun runStateOf(
    status: String,
    conclusion: String?,
): RunState =
    when (status.lowercase()) {
        "completed" ->
            when (conclusion?.lowercase()) {
                "success" -> RunState.Success
                "failure", "timed_out", "startup_failure", "action_required" -> RunState.Failure
                "cancelled" -> RunState.Cancelled
                "skipped", "neutral", "stale" -> RunState.Skipped
                else -> RunState.Unknown
            }
        "in_progress" -> RunState.Running
        "queued", "waiting", "pending", "requested" -> RunState.Queued
        else -> RunState.Unknown
    }

val RunState.label: String
    get() =
        when (this) {
            RunState.Success -> "Passed"
            RunState.Failure -> "Failed"
            RunState.Running -> "Running"
            RunState.Queued -> "Queued"
            RunState.Cancelled -> "Cancelled"
            RunState.Skipped -> "Skipped"
            RunState.Unknown -> "Unknown"
        }

data class GitHubUser(
    val login: String,
    val name: String?,
    val avatarUrl: String?,
    val publicRepos: Int,
)

data class Repo(
    val id: Long,
    val name: String,
    val fullName: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val forks: Int,
    val defaultBranch: String,
    val updatedAt: String,
    val pushedAt: String?,
    val htmlUrl: String,
    val archived: Boolean,
    val fork: Boolean,
)

data class Workflow(
    val id: Long,
    val name: String,
    val path: String,
    val state: String,
)

data class WorkflowRun(
    val id: Long,
    val name: String,
    val displayTitle: String,
    val runNumber: Int,
    val status: String,
    val conclusion: String?,
    val branch: String,
    val event: String,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val actor: String?,
) {
    val state: RunState get() = runStateOf(status, conclusion)
}

/** One repository row on the home screen: the repo and its latest workflow run, when known. */
data class RepoActions(
    val repo: Repo,
    val latestRun: WorkflowRun? = null,
    val totalRuns: Int = 0,
    val checked: Boolean = false,
)
