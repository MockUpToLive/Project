package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.RunFilter
import dev.bonki.bonkiactions.TrackerUiState
import dev.bonki.bonkiactions.data.ActivityRun
import dev.bonki.bonkiactions.data.Repo
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.WorkflowRun
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.data.relativeTime
import dev.bonki.bonkiactions.theme.BonkiSizes

/** Floating pill navigation with the four app tabs: Repos, Runs, Workflows, More. */
@Composable
fun AppBottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val tabs =
        listOf(
            "Repos" to R.drawable.ic_code,
            "Runs" to R.drawable.ic_history,
            "Workflows" to R.drawable.ic_work_filled,
            "More" to R.drawable.ic_settings_filled,
        )
    Box(
        modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = cs.surfaceContainerHigh,
            contentColor = cs.onSurface,
            shadowElevation = 8.dp,
            tonalElevation = 2.dp,
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEachIndexed { index, (label, icon) ->
                    val active = selected == index
                    Surface(
                        onClick = { onSelect(index) },
                        shape = CircleShape,
                        color = if (active) cs.secondaryContainer else Color.Transparent,
                        contentColor = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = label,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = label,
                                style = if (active) ty.labelSmallEmphasized else ty.labelSmall,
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
private fun TabTopBar(
    title: String,
    subtitle: String,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(cs.surfaceContainer)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = ty.displaySmallEmphasized, color = cs.onSurface)
            Text(subtitle, style = ty.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onRefresh != null) {
            RoundIconButton(R.drawable.ic_refresh, "Refresh", onRefresh, enabled = !refreshing)
        }
    }
}

/** Runs tab: the latest run of every tracked account's recent repositories, with filters. */
@Composable
fun RunsTabScreen(
    state: TrackerUiState,
    bottomBar: @Composable () -> Unit,
    onRefresh: () -> Unit,
    onFilterChange: (RunFilter) -> Unit,
    onOpenRun: (ActivityRun) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val filtered = state.activity.filter { matchesFilter(it.run.state, state.activityFilter) }
    val running = state.activity.count { it.run.state == RunState.Running || it.run.state == RunState.Queued }
    val failed = state.activity.count { it.run.state == RunState.Failure }
    val passed = state.activity.count { it.run.state == RunState.Success }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
            TabTopBar(
                title = "Runs",
                subtitle =
                    if (state.accounts.isEmpty()) {
                        "Add an account on the Repos tab"
                    } else {
                        "$passed passed · $failed failed · $running active · ${state.accounts.size} accounts"
                    },
                refreshing = state.activityLoading,
                onRefresh = onRefresh,
            )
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
                        bottom = contentPadding.calculateBottomPadding() + 110.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.accounts.isEmpty()) {
                    item { EmptyHint("No tracked accounts yet. Add one on the Repos tab.") }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatCard("Passed", passed.toString(), Modifier.weight(1f))
                            StatCard("Failed", failed.toString(), Modifier.weight(1f))
                            StatCard("Active", running.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        RunFilterRow(selected = state.activityFilter, onSelect = onFilterChange)
                    }
                    if (state.activityLoading && state.activity.isEmpty()) {
                        item {
                            LoadingRow("Loading recent runs across your accounts…")
                        }
                    }
                    state.activityError?.let { message ->
                        item { ErrorCard(message = message, onRetry = onRefresh) }
                    }
                    if (state.activity.isNotEmpty()) {
                        item { SectionHeader(text = "Recent runs · ${filtered.size}", modifier = Modifier.padding(top = 4.dp)) }
                    }
                    if (state.activity.isNotEmpty() && filtered.isEmpty()) {
                        item { EmptyHint("No runs match this filter.") }
                    }
                    items(
                        filtered,
                        key = { "${it.owner}/${it.repo.name}/${it.run.id}" },
                    ) { item ->
                        ActivityRunRow(item = item, onClick = { onOpenRun(item) })
                    }
                }
            }
        }
    }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) { bottomBar() }
    }
}

/** Workflows tab: workflows seen in the tracked repositories, grouped by workflow name. */
@Composable
fun WorkflowsTabScreen(
    state: TrackerUiState,
    bottomBar: @Composable () -> Unit,
    onRefresh: () -> Unit,
    onOpenRepo: (Repo) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val groups =
        state.activity
            .groupBy { it.run.name.ifBlank { "Workflow" } }
            .entries
            .sortedByDescending { entry -> entry.value.maxOfOrNull { it.run.updatedAt.ifBlank { it.run.createdAt } } ?: "" }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
            TabTopBar(
                title = "Workflows",
                subtitle =
                    if (state.accounts.isEmpty()) {
                        "Add an account on the Repos tab"
                    } else {
                        "${groups.size} workflows · ${state.activity.size} repositories checked"
                    },
                refreshing = state.activityLoading,
                onRefresh = onRefresh,
            )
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
                        bottom = contentPadding.calculateBottomPadding() + 110.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.accounts.isEmpty()) {
                    item { EmptyHint("No tracked accounts yet. Add one on the Repos tab.") }
                } else {
                    if (state.activityLoading && state.activity.isEmpty()) {
                        item { LoadingRow("Loading workflows across your accounts…") }
                    }
                    state.activityError?.let { message ->
                        item { ErrorCard(message = message, onRetry = onRefresh) }
                    }
                    if (!state.activityLoading && state.activity.isEmpty() && state.activityError == null) {
                        item { EmptyHint("No workflow runs found in the tracked repositories.") }
                    }
                    items(groups, key = { it.key }) { entry ->
                        WorkflowGroupCard(
                            name = entry.key,
                            items = entry.value,
                            onOpenRepo = onOpenRepo,
                        )
                    }
                }
            }
        }
    }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) { bottomBar() }
    }
}

/** More tab: settings, login, notifications, accounts, theme and about. */
@Composable
fun MoreTabScreen(
    state: TrackerUiState,
    bottomBar: @Composable () -> Unit,
    onThemeChange: (Int) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSetup: () -> Unit,
    onPaletteChange: (String) -> Unit,
    onCustomHexChange: (String) -> Unit,
    onOpenUpdate: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
            TabTopBar(
                title = "More",
                subtitle = if (state.signedIn) {
                    if (state.sessionLogin.isNotBlank()) "Signed in as @${state.sessionLogin}" else "Signed in"
                } else {
                    "Settings · public data · no token needed"
                },
            )
        },
    ) { innerPadding ->
        ContentSheet(innerPadding = innerPadding) { contentPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + 4.dp,
                            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + 4.dp,
                            top = contentPadding.calculateTopPadding() + 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 110.dp,
                        ),
            ) {
                SettingsContent(
                    state = state,
                    onThemeChange = onThemeChange,
                    onNotificationsChange = onNotificationsChange,
                    onRemoveAccount = onRemoveAccount,
                    onSignIn = onSignIn,
                    onSignOut = onSignOut,
                    onOpenAbout = onOpenAbout,
                    onOpenSetup = onOpenSetup,
                    onPaletteChange = onPaletteChange,
                    onCustomHexChange = onCustomHexChange,
                    onOpenUpdate = onOpenUpdate,
                )
            }
        }
    }
        Box(modifier = Modifier.align(Alignment.BottomCenter)) { bottomBar() }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = cs.surfaceContainer) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(value, style = ty.headlineSmallEmphasized, color = cs.onSurface)
            Text(label, style = ty.labelMedium, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun LoadingRow(text: String) {
    val ty = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
            text,
            style = ty.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** Filter chips for runs: All, Running, Passed, Failed. */
@Composable
fun RunFilterRow(
    selected: RunFilter,
    onSelect: (RunFilter) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RunFilter.entries.forEach { filter ->
            val active = filter == selected
            Surface(
                onClick = { onSelect(filter) },
                shape = CircleShape,
                color = if (active) cs.secondaryContainer else cs.surfaceContainerHigh,
                contentColor = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant,
            ) {
                Text(
                    text = filter.label,
                    style = if (active) ty.labelLargeEmphasized else ty.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun matchesFilter(state: RunState, filter: RunFilter): Boolean =
    when (filter) {
        RunFilter.All -> true
        RunFilter.Running -> state == RunState.Running || state == RunState.Queued
        RunFilter.Passed -> state == RunState.Success
        RunFilter.Failed -> state == RunState.Failure
    }

@Composable
private fun ActivityRunRow(
    item: ActivityRun,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val run = item.run
    val pair = statusColors(run.state)
    Surface(
        onClick = onClick,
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
                    text = "${item.owner}/${item.repo.name}",
                    style = ty.bodyMedium,
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val whenText = relativeTime(run.updatedAt.ifBlank { run.createdAt })
                val meta =
                    listOfNotNull(
                        "#${run.runNumber}",
                        run.branch.takeIf { it.isNotBlank() },
                        run.actor?.takeIf { it.isNotBlank() },
                        whenText.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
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

@Composable
private fun WorkflowGroupCard(
    name: String,
    items: List<ActivityRun>,
    onOpenRepo: (Repo) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val passed = items.count { it.run.state == RunState.Success }
    val failed = items.count { it.run.state == RunState.Failure }
    val running = items.count { it.run.state == RunState.Running || it.run.state == RunState.Queued }
    val latest = items.maxByOrNull { it.run.updatedAt.ifBlank { it.run.createdAt } }
    val latestPair = latest?.let { statusColors(it.run.state) }
    Surface(
        onClick = { latest?.let { onOpenRepo(it.repo) } },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(
                    iconRes = R.drawable.ic_work_filled,
                    container = cs.primaryContainer,
                    content = cs.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = name,
                        style = ty.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${items.size} repositories · latest ${relativeTime(latest?.run?.updatedAt?.ifBlank { latest.run.createdAt })}",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (latest != null && latestPair != null) {
                    Pill(text = latest.run.state.label, container = latestPair.container, content = latestPair.content)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (passed > 0) {
                    val pair = statusColors(RunState.Success)
                    Pill("$passed passed", pair.container, pair.content)
                }
                if (failed > 0) {
                    val pair = statusColors(RunState.Failure)
                    Pill("$failed failed", pair.container, pair.content)
                }
                if (running > 0) {
                    val pair = statusColors(RunState.Running)
                    Pill("$running active", pair.container, pair.content)
                }
                items.take(3).forEach { item ->
                    Pill("${item.owner}/${item.repo.name}", cs.surfaceContainerHigh, cs.onSurfaceVariant)
                }
            }
        }
    }
}
