package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import dev.bonki.bonkiactions.RunFilter
import dev.bonki.bonkiactions.TrackerUiState
import dev.bonki.bonkiactions.data.Repo
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.Workflow
import dev.bonki.bonkiactions.data.WorkflowRun
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.data.relativeTime
import dev.bonki.bonkiactions.theme.BonkiSizes
import dev.bonki.bonkiactions.theme.BonkiSpacing

@Composable
fun RepoDetailScreen(
    repo: Repo,
    state: TrackerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenRun: (WorkflowRun) -> Unit,
    onRunFilterChange: (RunFilter) -> Unit,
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
                Text(
                    text = repo.name,
                    style = ty.titleLargeEmphasized,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                RoundIconButton(
                    iconRes = R.drawable.ic_arrow_forward,
                    contentDescription = "Open on GitHub",
                    onClick = { uri.openUri(repo.htmlUrl) },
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
                item { RepoHeader(repo = repo, onOpen = { uri.openUri(repo.htmlUrl) }) }

                val latest = state.runs.firstOrNull()
                if (latest != null) {
                    item { LatestRunCard(run = latest, onOpen = { onOpenRun(latest) }) }
                }

                if (state.detailLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                "Loading workflows and runs…",
                                style = ty.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }

                state.detailError?.let { message ->
                    item { ErrorCard(message = message, onRetry = onRetry) }
                }

                if (!state.detailLoading && state.detailError == null) {
                    item {
                        SectionHeader(
                            text = "Workflows · ${state.workflows.size}",
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (state.workflows.isEmpty()) {
                        item { EmptyHint("No workflows in this repository.") }
                    }
                    items(state.workflows, key = { it.id }) { workflow -> WorkflowRow(workflow) }

                    val visibleRuns =
                        state.runs.filter { run ->
                            when (state.detailRunFilter) {
                                RunFilter.All -> true
                                RunFilter.Running -> run.state == RunState.Running || run.state == RunState.Queued
                                RunFilter.Passed -> run.state == RunState.Success
                                RunFilter.Failed -> run.state == RunState.Failure
                            }
                        }
                    val passed = state.runs.count { it.state == RunState.Success }
                    val failed = state.runs.count { it.state == RunState.Failure }
                    item {
                        SectionHeader(
                            text = "Recent runs · ${state.runs.size} · $passed passed · $failed failed",
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    if (state.runs.isNotEmpty()) {
                        item {
                            RunFilterRow(selected = state.detailRunFilter, onSelect = onRunFilterChange)
                        }
                    }
                    if (state.runs.isEmpty()) {
                        item { EmptyHint("No workflow runs yet.") }
                    } else if (visibleRuns.isEmpty()) {
                        item { EmptyHint("No runs match this filter.") }
                    }
                    items(visibleRuns, key = { it.id }) { run ->
                        RunRow(run = run, onOpen = { onOpenRun(run) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoHeader(repo: Repo, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(repo.fullName, style = ty.labelMediumEmphasized, color = cs.primary)
        Text(
            text = repo.description?.takeIf { it.isNotBlank() } ?: "No description",
            style = ty.bodyMedium,
            color = if (repo.description.isNullOrBlank()) cs.onSurfaceVariant else cs.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repo.language?.let { Pill(it, cs.surfaceContainer, cs.onSurface) }
            Pill("★ ${repo.stars}", cs.surfaceContainer, cs.onSurface, iconRes = R.drawable.ic_star_filled)
            Pill("${repo.forks} forks", cs.surfaceContainer, cs.onSurface)
            if (repo.defaultBranch.isNotBlank()) {
                Pill(repo.defaultBranch, cs.secondaryContainer, cs.onSecondaryContainer)
            }
            if (repo.archived) Pill("Archived", cs.errorContainer, cs.onErrorContainer)
            if (repo.fork) Pill("Fork", cs.tertiaryContainer, cs.onTertiaryContainer)
        }
        val updated = relativeTime(repo.pushedAt ?: repo.updatedAt)
        if (updated.isNotEmpty()) {
            Text("Updated $updated", style = ty.labelSmall, color = cs.onSurfaceVariant)
        }
        Surface(
            onClick = onOpen,
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            contentColor = cs.onSurface,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(BonkiSizes.inlineIcon),
                )
                Text(
                    "Open repository on GitHub",
                    style = ty.labelLarge,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun LatestRunCard(run: WorkflowRun, onOpen: () -> Unit) {
    val ty = MaterialTheme.typography
    val pair = statusColors(run.state)
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = pair.container,
        contentColor = pair.content,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(run.state.iconRes),
                contentDescription = null,
                tint = pair.content,
                modifier = Modifier.size(30.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Latest run · ${run.state.label}", style = ty.labelMediumEmphasized)
                Text(
                    text = run.name,
                    style = ty.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val whenText = relativeTime(run.updatedAt.ifBlank { run.createdAt })
                Text(
                    text = "#${run.runNumber} · ${run.branch} · $whenText",
                    style = ty.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_arrow_forward),
                contentDescription = "Open run on GitHub",
                tint = pair.content,
                modifier = Modifier.size(BonkiSizes.inlineIcon),
            )
        }
    }
}

@Composable
private fun WorkflowRow(workflow: Workflow) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val active = workflow.state == "active"
    val activePair = statusColors(RunState.Success)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(
                iconRes = R.drawable.ic_work_filled,
                container = cs.primaryContainer,
                content = cs.onPrimaryContainer,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = workflow.name,
                    style = ty.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = workflow.path,
                    style = ty.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val stateLabel = workflow.state.ifBlank { "unknown" }.replaceFirstChar { it.uppercase() }
            if (active) {
                Pill(stateLabel, activePair.container, activePair.content)
            } else {
                Pill(stateLabel, cs.surfaceContainerHighest, cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RunRow(run: WorkflowRun, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val pair = statusColors(run.state)
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusBadge(run.state)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = run.name,
                    style = ty.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = run.displayTitle,
                    style = ty.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(run.branch.takeIf { it.isNotBlank() }, run.event.takeIf { it.isNotBlank() }).joinToString(" · ")
                val whenText = relativeTime(run.updatedAt.ifBlank { run.createdAt })
                if (meta.isNotEmpty() || whenText.isNotEmpty()) {
                    Text(
                        text = listOf(meta, whenText).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = ty.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Pill(text = run.state.label, container = pair.container, content = pair.content)
        }
    }
}
