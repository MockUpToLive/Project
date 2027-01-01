package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.TrackerUiState
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.WorkflowJob
import dev.bonki.bonkiactions.data.WorkflowRun
import dev.bonki.bonkiactions.data.durationText
import dev.bonki.bonkiactions.data.itemLabel
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.data.relativeTime
import dev.bonki.bonkiactions.theme.BonkiSizes

/** A run inside the app: its jobs and each job's steps, followed live until it finishes. */
@Composable
fun RunDetailScreen(
    owner: String,
    repoName: String,
    run: WorkflowRun,
    state: TrackerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val uri = LocalUriHandler.current

    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceContainer)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(R.drawable.ic_arrow_back, "Back", onBack)
                Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        text = run.name,
                        style = ty.titleLargeEmphasized,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$owner/$repoName · Run #${run.runNumber}",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton(
                    iconRes = R.drawable.ic_arrow_forward,
                    contentDescription = "Open on GitHub",
                    onClick = { uri.openUri(run.htmlUrl) },
                    enabled = run.htmlUrl.isNotBlank(),
                )
            }
        },
    ) { innerPadding ->
        ContentSheet(innerPadding = innerPadding) { contentPadding ->
            val direction = LocalLayoutDirection.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = contentPadding.calculateStartPadding(direction) + 8.dp,
                        end = contentPadding.calculateEndPadding(direction) + 8.dp,
                        top = contentPadding.calculateTopPadding() + 4.dp,
                        bottom = contentPadding.calculateBottomPadding() + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { RunHero(run = run, live = state.runLive) }
                item { RunMeta(run = run, jobs = state.runJobs) }

                if (state.runLoading && state.runJobs.isEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                "Loading jobs and steps…",
                                style = ty.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }

                state.runError?.let { message ->
                    item { ErrorCard(message = message, onRetry = onRetry) }
                }

                if (state.runJobs.isNotEmpty()) {
                    val doneJobs = state.runJobs.count { it.state == RunState.Success || it.state == RunState.Failure }
                    val failedJobs = state.runJobs.count { it.state == RunState.Failure }
                    val stepCount = state.runJobs.sumOf { it.steps.size }
                    val doneSteps = state.runJobs.sumOf { job -> job.steps.count { it.state == RunState.Success || it.state == RunState.Failure } }
                    item {
                        SectionHeader(
                            text = "Jobs · ${state.runJobs.size} · $doneJobs done · $failedJobs failed",
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    item {
                        ProgressCard(
                            doneJobs = doneJobs,
                            totalJobs = state.runJobs.size,
                            doneSteps = doneSteps,
                            totalSteps = stepCount,
                            live = state.runLive,
                        )
                    }
                    items(state.runJobs, key = { it.id }) { job -> JobCard(job) }
                } else if (!state.runLoading && state.runError == null) {
                    item { EmptyHint("This run has no jobs yet.") }
                }

                item { SectionHeader(text = "Process", modifier = Modifier.padding(top = 8.dp)) }
                item { ProcessNotice(live = state.runLive) }
            }
        }
    }
}

@Composable
private fun RunHero(run: WorkflowRun, live: Boolean) {
    val ty = MaterialTheme.typography
    val pair = statusColors(run.state)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = pair.container,
        contentColor = pair.content,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(run.state.iconRes),
                    contentDescription = null,
                    tint = pair.content,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = run.state.label,
                    style = ty.titleLargeEmphasized,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Text(
                text = run.displayTitle,
                style = ty.titleMediumEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (live) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = pair.content)
                    Text("Live · updates every 8 seconds", style = ty.labelMedium)
                } else {
                    Text(
                        text = "Updated ${relativeTime(run.updatedAt.ifBlank { run.createdAt })}",
                        style = ty.labelMedium,
                    )
                }
                val heroDuration =
                    durationText(
                        run.startedAt ?: run.createdAt,
                        if (run.isFinished) run.updatedAt else null,
                    )
                if (heroDuration.isNotBlank()) {
                    Text("· $heroDuration", style = ty.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun RunMeta(run: WorkflowRun, jobs: List<WorkflowJob>) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val duration = durationText(run.startedAt ?: run.createdAt, if (run.isFinished) run.updatedAt else null)
    val steps = jobs.sumOf { it.steps.size }
    val jobsValue =
        if (jobs.isEmpty()) {
            "—"
        } else {
            "${jobs.size}${if (steps > 0) " · $steps steps" else ""}"
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaRow("Workflow", run.name)
            MetaRow("Run number", "#${run.runNumber}")
            MetaRow("Run ID", run.id.toString())
            MetaRow("Branch", run.branch.ifBlank { "—" })
            MetaRow("Event", run.event.ifBlank { "—" })
            MetaRow("Actor", run.actor ?: "—")
            MetaRow("Jobs", jobsValue)
            MetaRow("Created", relativeTime(run.createdAt).ifBlank { "—" })
            MetaRow("Started", relativeTime(run.startedAt ?: run.createdAt).ifBlank { "—" })
            MetaRow("Duration", duration.ifBlank { "—" })
            MetaRow("Status", run.state.label)
        }
    }
}

/** How far the run is: finished jobs and finished steps of all jobs. */
@Composable
private fun ProgressCard(
    doneJobs: Int,
    totalJobs: Int,
    doneSteps: Int,
    totalSteps: Int,
    live: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (live) "Progress · live" else "Progress",
                style = ty.titleSmallEmphasized,
                color = cs.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressStat("Jobs done", "$doneJobs / $totalJobs", Modifier.weight(1f))
                ProgressStat("Steps done", "$doneSteps / $totalSteps", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProgressStat(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Surface(modifier = modifier, shape = MaterialTheme.shapes.medium, color = cs.surfaceContainerHigh) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = ty.titleLargeEmphasized, color = cs.onSurface)
            Text(label, style = ty.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    val ty = MaterialTheme.typography
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = ty.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        Text(
            text = value,
            style = ty.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun JobCard(job: WorkflowJob) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val pair = statusColors(job.state)
    val duration = durationText(job.startedAt, job.completedAt)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(
                    iconRes = job.state.iconRes,
                    container = pair.container,
                    content = pair.content,
                    size = 36.dp,
                    iconSize = 18.dp,
                    contentDescription = job.state.itemLabel,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        text = job.name,
                        style = ty.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val runner = job.runnerName?.takeIf { it.isNotBlank() }
                    val stepCount =
                        if (job.steps.isEmpty()) {
                            null
                        } else {
                            val doneSteps = job.steps.count { it.state == RunState.Success || it.state == RunState.Failure }
                            "$doneSteps / ${job.steps.size} steps"
                        }
                    val meta = listOfNotNull(runner, stepCount, duration.takeIf { it.isNotBlank() }).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = ty.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Pill(text = job.state.itemLabel, container = pair.container, content = pair.content)
            }

            if (job.steps.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    job.steps.forEach { step ->
                        val stepPair = statusColors(step.state)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconCircle(
                                iconRes = step.state.iconRes,
                                container = stepPair.container,
                                content = stepPair.content,
                                size = 24.dp,
                                iconSize = 14.dp,
                                contentDescription = step.state.itemLabel,
                            )
                            Text(
                                text = step.name,
                                style = ty.bodyMedium,
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                            )
                            Text(
                                text = step.state.itemLabel,
                                style = ty.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessNotice(live: Boolean) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Text(
            text =
                if (live) {
                    "This run is still in progress. Each job and step updates here every 8 seconds."
                } else {
                    "Each job and step of this run is shown above. Start the workflow again to watch it live."
                },
            style = ty.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}
