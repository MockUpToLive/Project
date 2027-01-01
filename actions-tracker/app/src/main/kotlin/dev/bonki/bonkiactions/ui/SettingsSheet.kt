package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.TrackerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: TrackerUiState,
    onThemeChange: (Int) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
        contentColor = cs.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Settings", style = ty.headlineMediumEmphasized, color = cs.onSurface)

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
                            "Every 30 minutes the app checks up to 3 accounts and alerts when a run finishes. " +
                                "Everything runs on the device.",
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
                    "No accounts yet. Add one on the home screen.",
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

            // Theme
            Text("Theme", style = ty.titleSmallEmphasized, color = cs.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("System", "Light", "Dark").forEachIndexed { index, label ->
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
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text("Done", style = ty.labelLargeEmphasized)
            }
        }
    }
}
