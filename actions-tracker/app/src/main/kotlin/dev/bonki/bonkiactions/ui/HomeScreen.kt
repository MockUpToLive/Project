package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.TrackerUiState
import dev.bonki.bonkiactions.data.Repo
import dev.bonki.bonkiactions.data.RepoActions
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.data.relativeTime
import dev.bonki.bonkiactions.theme.BonkiSizes

private const val MAX_RUNS_CHECKED = 30

@Composable
fun HomeScreen(
    state: TrackerUiState,
    onUsernameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRefresh: () -> Unit,
    onOpenRepo: (Repo) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val subtitle =
        when (val user = state.user) {
            null -> "GitHub Actions tracker"
            else -> "@${user.login} · ${state.repos.size} public repositories"
        }

    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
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
                    Text("Actions", style = ty.displaySmallEmphasized, color = cs.onSurface)
                    Text(subtitle, style = ty.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (state.user != null) {
                    RoundIconButton(R.drawable.ic_refresh, "Refresh", onRefresh, enabled = !state.loading)
                }
                RoundIconButton(R.drawable.ic_settings_filled, "Settings", onOpenSettings)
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
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (state.user == null) {
                    item {
                        Onboarding(
                            state = state,
                            onUsernameChange = onUsernameChange,
                            onSubmit = onSubmit,
                        )
                    }
                } else {
                    val user = state.user
                    val checked = state.repos.filter { it.checked }
                    val passing = checked.count { it.latestRun?.state == RunState.Success }
                    val failing = checked.count { it.latestRun?.state == RunState.Failure }
                    val active =
                        checked.count {
                            it.latestRun?.state == RunState.Running || it.latestRun?.state == RunState.Queued
                        }
                    val fetchingRuns =
                        state.loadedRuns < minOf(state.repos.size, MAX_RUNS_CHECKED) && !state.runsFetchStopped

                    item {
                        AccountHeader(
                            login = user.login,
                            name = user.name,
                            publicRepos = user.publicRepos,
                            passing = passing,
                            failing = failing,
                            active = active,
                            loadedRuns = state.loadedRuns,
                            totalToCheck = minOf(state.repos.size, MAX_RUNS_CHECKED),
                            fetchingRuns = fetchingRuns,
                        )
                    }
                    item {
                        UsernameRow(
                            value = state.usernameInput,
                            onValueChange = onUsernameChange,
                            onSubmit = onSubmit,
                            enabled = !state.loading,
                        )
                    }
                    if (state.runsFetchStopped) {
                        item {
                            NoticeCard(
                                text =
                                    "GitHub rate limit reached. Latest runs are shown for the first " +
                                        "${state.loadedRuns} repositories. Add a personal access token in Settings " +
                                        "to check all of them.",
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                    item {
                        SectionHeader(
                            text = "Repositories · ${state.repos.size}",
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    if (state.repos.isEmpty()) {
                        item { EmptyHint("This account has no public repositories yet.") }
                    }
                    itemsIndexed(state.repos, key = { _, item -> item.repo.id }) { index, item ->
                        RepoRow(
                            item = item,
                            index = index + 1,
                            fetchingRuns = fetchingRuns,
                            onClick = { onOpenRepo(item.repo) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Onboarding(
    state: TrackerUiState,
    onUsernameChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 28.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_code),
                contentDescription = null,
                tint = cs.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text("Track your Actions", style = ty.headlineSmallEmphasized, color = cs.onSurface, textAlign = TextAlign.Center)
        Text(
            text = "See every public repository of a GitHub account, its workflows and its latest runs.",
            style = ty.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = state.usernameInput,
            onValueChange = onUsernameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("GitHub username") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_person_filled), contentDescription = null) },
            singleLine = true,
            enabled = !state.loading,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        )
        Button(
            onClick = onSubmit,
            enabled = state.usernameInput.isNotBlank() && !state.loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Track account", style = ty.labelLargeEmphasized)
        }
        if (state.loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    "Loading repositories…",
                    style = ty.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
        state.error?.let { message -> ErrorCard(message = message, onRetry = onSubmit) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Try", style = ty.labelMedium, color = cs.onSurfaceVariant)
            listOf("SwitchToWork", "MockUpToLive", "torvalds").forEach { name ->
                Surface(
                    onClick = {
                        onUsernameChange(name)
                        onSubmit()
                    },
                    shape = CircleShape,
                    color = cs.surfaceContainerHigh,
                    contentColor = cs.onSurfaceVariant,
                ) {
                    Text(name, style = ty.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun UsernameRow(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        label = { Text("GitHub username") },
        leadingIcon = { Icon(painterResource(R.drawable.ic_person_filled), contentDescription = null) },
        trailingIcon = {
            RoundIconButton(
                iconRes = R.drawable.ic_search,
                contentDescription = "Track account",
                onClick = onSubmit,
                enabled = enabled && value.isNotBlank(),
                modifier = Modifier.padding(end = 4.dp),
            )
        },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
    )
}

@Composable
private fun AccountHeader(
    login: String,
    name: String?,
    publicRepos: Int,
    passing: Int,
    failing: Int,
    active: Int,
    loadedRuns: Int,
    totalToCheck: Int,
    fetchingRuns: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(name = login, index = 0, size = 56.dp)
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(name ?: login, style = ty.titleLargeEmphasized, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "@$login · $publicRepos public repositories",
                    style = ty.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(label = "Passing", value = passing.toString(), modifier = Modifier.weight(1f))
            StatCard(label = "Failing", value = failing.toString(), modifier = Modifier.weight(1f))
            StatCard(label = "Active", value = active.toString(), modifier = Modifier.weight(1f))
        }
        if (fetchingRuns || loadedRuns > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (fetchingRuns) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                }
                Text(
                    text =
                        if (fetchingRuns) {
                            "Checking latest runs… $loadedRuns of $totalToCheck"
                        } else {
                            "Latest runs checked for $loadedRuns of $totalToCheck repositories"
                        },
                    style = ty.labelMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = if (fetchingRuns) 8.dp else 0.dp),
                )
            }
        }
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
private fun RepoRow(
    item: RepoActions,
    index: Int,
    fetchingRuns: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val repo = item.repo
    val latest = item.latestRun

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        contentColor = cs.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialAvatar(name = repo.name, index = index, size = BonkiSizes.avatar)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = repo.name,
                    style = ty.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = repo.description?.takeIf { it.isNotBlank() } ?: repo.language ?: "No description",
                    style = ty.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (latest != null) {
                    val pair = statusColors(latest.state)
                    Pill(text = latest.state.label, container = pair.container, content = pair.content)
                    Text(
                        text = relativeTime(latest.updatedAt.ifBlank { latest.createdAt }),
                        style = ty.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                } else if (!item.checked && fetchingRuns) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("No runs", style = ty.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
