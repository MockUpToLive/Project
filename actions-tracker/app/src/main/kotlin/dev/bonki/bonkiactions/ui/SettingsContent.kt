package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.TrackerUiState
import dev.bonki.bonkiactions.theme.AppPalettes
import dev.bonki.bonkiactions.theme.PALETTE_CUSTOM
import dev.bonki.bonkiactions.theme.PALETTE_DYNAMIC
import dev.bonki.bonkiactions.theme.parseHexColor

/** Settings sections, shown in the More tab. */
@Composable
fun SettingsContent(
    state: TrackerUiState,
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
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Public data note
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
                Icon(
                    painter = painterResource(R.drawable.ic_code),
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.padding(end = 10.dp),
                )
                Column {
                    Text("Public GitHub data only", style = ty.titleSmallEmphasized, color = cs.primary)
                    Text(
                        "No login or token is needed. The app reads github.com pages directly, " +
                            "so there is no API request limit.",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        // Optional GitHub login with session cookies
        Text("GitHub login · optional", style = ty.titleSmallEmphasized, color = cs.primary)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            contentColor = cs.onSurface,
        ) {
            if (state.signedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_key_filled),
                        contentDescription = null,
                        tint = cs.primary,
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(
                            text = if (state.sessionLogin.isNotBlank()) "Signed in as @${state.sessionLogin}" else "Signed in",
                            style = ty.titleMedium,
                            color = cs.onSurface,
                        )
                        Text(
                            "GitHub requests use your session cookie on this device.",
                            style = ty.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onSignOut) {
                        Text("Sign out", color = cs.error)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Public pages work without login. Sign in to let the app use your GitHub session " +
                            "cookies, like PebbleTube does. No token is needed.",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Button(
                        onClick = onSignIn,
                        enabled = !state.signingIn,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_person_filled),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(if (state.signingIn) "Signing in…" else "Sign in with GitHub", style = ty.labelLargeEmphasized)
                    }
                }
            }
        }

        // Notifications
        Text("Notifications", style = ty.titleSmallEmphasized, color = cs.primary)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = cs.surfaceContainer,
            contentColor = cs.onSurface,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Workflow run alerts", style = ty.titleMedium)
                    Text(
                        "Every minute the app checks up to 3 accounts and alerts when a run finishes. " +
                            "Android may delay checks when the phone is idle. Everything runs on the device.",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.notificationsEnabled,
                    onCheckedChange = onNotificationsChange,
                    enabled = state.accounts.isNotEmpty(),
                )
            }
        }

        // Tracked accounts
        Text("Tracked accounts · ${state.accounts.size}", style = ty.titleSmallEmphasized, color = cs.primary)
        if (state.accounts.isEmpty()) {
            Text(
                "No accounts yet. Add one on the Repos tab.",
                style = ty.bodySmall,
                color = cs.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.accounts.forEach { login ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cs.surfaceContainer,
                        contentColor = cs.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InitialAvatar(name = login, index = 0, size = 36.dp)
                            Text(
                                text = login,
                                style = ty.titleMedium,
                                modifier = Modifier.weight(1f).padding(start = 10.dp),
                                maxLines = 1,
                            )
                            TextButton(onClick = { onRemoveAccount(login) }) {
                                Text("Remove", color = cs.error)
                            }
                        }
                    }
                }
            }
        }

        // Color palette
        Text("Color palette", style = ty.titleSmallEmphasized, color = cs.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val options = listOf(PALETTE_DYNAMIC to "Dynamic") + AppPalettes.map { it.id to it.label } + (PALETTE_CUSTOM to "Custom")
            options.forEach { (id, label) ->
                val selected = state.paletteId == id
                val preview = AppPalettes.firstOrNull { it.id == id }?.let { androidx.compose.ui.graphics.Color(it.seed) }
                Surface(
                    onClick = { onPaletteChange(id) },
                    shape = CircleShape,
                    color = if (selected) cs.secondaryContainer else cs.surfaceContainerHigh,
                    contentColor = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (preview != null) {
                            Surface(
                                modifier = Modifier.size(14.dp),
                                shape = CircleShape,
                                color = preview,
                            ) {}
                        }
                        Text(
                            text = label,
                            style = if (selected) ty.labelLargeEmphasized else ty.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (state.paletteId == PALETTE_DYNAMIC) {
            Text(
                "Dynamic uses your wallpaper colors on Android 12 and newer. Older Android uses Bonki Blue.",
                style = ty.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (state.paletteId == PALETTE_CUSTOM) {
            var hexText by rememberSaveable(state.customHex) { mutableStateOf(state.customHex) }
            val valid = parseHexColor(hexText) != null
            OutlinedTextField(
                value = hexText,
                onValueChange = {
                    hexText = it
                    if (parseHexColor(it) != null) onCustomHexChange(it)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Hex color") },
                placeholder = { Text("#FF5722") },
                leadingIcon = {
                    Surface(
                        modifier = Modifier.size(22.dp),
                        shape = CircleShape,
                        color = parseHexColor(hexText) ?: cs.outlineVariant,
                    ) {}
                },
                isError = !valid,
                supportingText = { Text(if (valid) "Used for buttons, chips and cards." else "Enter a hex color like #FF5722.") },
                singleLine = true,
            )
        }

        // Theme
        Text("Theme", style = ty.titleSmallEmphasized, color = cs.primary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("System", "Light", "Dark", "Pitch black").forEachIndexed { index, label ->
                val selected = state.themeMode == index
                Surface(
                    onClick = { onThemeChange(index) },
                    shape = CircleShape,
                    color = if (selected) cs.secondaryContainer else cs.surfaceContainerHigh,
                    contentColor = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                ) {
                    Text(
                        text = label,
                        style = if (selected) ty.labelLargeEmphasized else ty.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        maxLines = 1,
                    )
                }
            }
        }

        // Updates and about
        Text("App", style = ty.titleSmallEmphasized, color = cs.primary)
        Surface(
            onClick = onOpenUpdate,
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
                    iconRes = R.drawable.ic_refresh,
                    container = cs.tertiaryContainer,
                    content = cs.onTertiaryContainer,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("App update", style = ty.titleMediumEmphasized)
                    Text(
                        "Check for a new version and install it in the app",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }
        Surface(
            onClick = onOpenAbout,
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
                    iconRes = R.drawable.ic_code,
                    container = cs.primaryContainer,
                    content = cs.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("About app & developer", style = ty.titleMediumEmphasized)
                    Text(
                        "GitActions · BonkerUnkil (Bonki) · MockUpToAlive · Telegram channel",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }
        Surface(
            onClick = onOpenSetup,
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
                    iconRes = R.drawable.ic_tune,
                    container = cs.secondaryContainer,
                    content = cs.onSecondaryContainer,
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Show setup again", style = ty.titleMediumEmphasized)
                    Text(
                        "Open the welcome and developer pages.",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
        }
    }
}
