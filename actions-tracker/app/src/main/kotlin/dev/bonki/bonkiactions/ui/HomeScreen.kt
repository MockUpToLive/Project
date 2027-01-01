package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onNewAccountInputChange: (String) -> Unit,
    onConfirmAddAccount: () -> Unit,
    onDismissAddAccount: () -> Unit,
    onFilterChange: (dev.bonki.bonkiactions.RepoFilter) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val subtitle =
        when (val user = state.user) {
            null -> "GitHub Actions tracker · public data"
            else -> "@${user.login} · ${state.repos.size} public repositories · ${state.accounts.size} accounts"
        }

    if (state.showAddAccount) {
        AddAccountDialog(
            value = state.newAccountInput,
            onValueChange = onNewAccountInputChange,
            onConfirm = onConfirmAddAccount,
            onDismiss = onDismissAddAccount,
        )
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
                    val filtered =
                        state.repos.filter { item ->
                            when (state.filter) {
                                dev.bonki.bonkiactions.RepoFilter.All -> true
                                dev.bonki.bonkiactions.RepoFilter.Passing -> item.latestRun?.state == RunState.Success
                                dev.bonki.bonkiactions.RepoFilter.Failing -> item.latestRun?.state == RunState.Failure
                                dev.bonki.bonkiactions.RepoFilter.Active -> {
                                    item.latestRun?.state == RunState.Running ||
                                        item.latestRun?.state == RunState.Queued
                                }
                                dev.bonki.bonkiactions.RepoFilter.NoRuns -> item.checked && item.latestRun == null
                            }
                        }

                    item {
                        AccountsRow(
                            accounts = state.accounts,
                            activeLogin = user.login,
                            onSwitchAccount = onSwitchAccount,
                            onAddAccount = onAddAccount,
                        )
                    }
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
                    if (state.runsFetchStopped) {
                        item {
                            NoticeCard(
                                text =
                                    (state.rateLimitMessage ?: "GitHub public request limit reached.") +
                                        " Latest runs are shown for the first ${state.loadedRuns} repositories. " +
                                        "Tap a repository to load its workflows and runs.",
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                    item {
                        FilterRow(
                            selected = state.filter,
                            onSelect = onFilterChange,
                        )
                    }
                    item {
                        SectionHeader(
                            text = "Repositories · ${filtered.size}",
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    if (state.repos.isEmpty()) {
                        item { EmptyHint("This account has no public repositories yet.") }
                    } else if (filtered.isEmpty()) {
                        item { EmptyHint("No repositories match this filter.") }
                    }
                    itemsIndexed(filtered, key = { _, item -> item.repo.id }) { index, item ->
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
private fun AddAccountDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Add GitHub account", style = MaterialTheme.typography.headlineSmallEmphasized) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter a GitHub username. The app reads only public data. No login or token is needed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("GitHub username") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_person_filled), contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onConfirm() }),
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = value.isNotBlank()) { Text("Add account") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AccountsRow(
    accounts: List<String>,
    activeLogin: String,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        accounts.forEach { login ->
            val selected = login.equals(activeLogin, ignoreCase = true)
            Surface(
                onClick = { onSwitchAccount(login) },
                shape = CircleShape,
                color = if (selected) cs.secondaryContainer else cs.surfaceContainerHigh,
                contentColor = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_person_filled), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = login,
                        style = if (selected) ty.labelLargeEmphasized else ty.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
        Surface(
            onClick = onAddAccount,
            shape = CircleShape,
            color = cs.primaryContainer,
            contentColor = cs.onPrimaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Add account", style = ty.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
private fun FilterRow(
    selected: dev.bonki.bonkiactions.RepoFilter,
    onSelect: (dev.bonki.bonkiactions.RepoFilter) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dev.bonki.bonkiactions.RepoFilter.entries.forEach { filter ->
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
            text = "See every public repository of a GitHub account, its workflows and its latest runs. No login or token needed.",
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(name = login, index = 0, size = 52.dp)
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp),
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
