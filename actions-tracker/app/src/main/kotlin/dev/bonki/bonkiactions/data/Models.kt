package dev.bonki.bonkiactions.data

import androidx.compose.runtime.Immutable
import java.time.Duration
import java.time.Instant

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

/** The label of a job or step, which is "done", "in progress" or "queued". */
val RunState.itemLabel: String
    get() =
        when (this) {
            RunState.Success -> "Done"
            RunState.Failure -> "Failed"
            RunState.Running -> "In progress"
            RunState.Queued -> "Queued"
            RunState.Cancelled -> "Cancelled"
            RunState.Skipped -> "Skipped"
            RunState.Unknown -> "Waiting"
        }

@Immutable
data class GitHubUser(
    val login: String,
    val name: String?,
    val avatarUrl: String?,
    val publicRepos: Int,
)

@Immutable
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

@Immutable
data class Workflow(
    val id: Long,
    val name: String,
    val path: String,
    val state: String,
)

@Immutable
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
    val startedAt: String? = null,
    val htmlUrl: String,
    val actor: String?,
) {
    val state: RunState get() = runStateOf(status, conclusion)
    val isFinished: Boolean get() = status.equals("completed", ignoreCase = true)
}

@Immutable
data class JobStep(
    val number: Int,
    val name: String,
    val status: String,
    val conclusion: String?,
) {
    val state: RunState get() = runStateOf(status, conclusion)
}

@Immutable
data class WorkflowJob(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val startedAt: String?,
    val completedAt: String?,
    val runnerName: String?,
    val steps: List<JobStep>,
) {
    val state: RunState get() = runStateOf(status, conclusion)
}

/** One repository row on the home screen: the repo and its latest workflow run, when known. */
@Immutable
data class RepoActions(
    val repo: Repo,
    val latestRun: WorkflowRun? = null,
    val totalRuns: Int = 0,
    val checked: Boolean = false,
)

/** A repository's latest run, linked to its account, for the Runs and Workflows tabs. */
@Immutable
data class ActivityRun(
    val owner: String,
    val repo: Repo,
    val run: WorkflowRun,
)

/** "1m 20s" from two ISO-8601 timestamps; [endIso] null means now (a run still in progress). */
fun durationText(startIso: String?, endIso: String?): String {
    if (startIso.isNullOrBlank()) return ""
    return try {
        val start = Instant.parse(startIso)
        val end = if (endIso.isNullOrBlank()) Instant.now() else Instant.parse(endIso)
        val seconds = Duration.between(start, end).seconds.coerceAtLeast(0)
        when {
            seconds < 60 -> "${seconds}s"
            seconds < 3_600 -> "${seconds / 60}m ${seconds % 60}s"
            else -> "${seconds / 3_600}h ${(seconds % 3_600) / 60}m"
        }
    } catch (e: Exception) {
        ""
    }
}
