package dev.bonki.bonkiactions.ui

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.data.UpdateChecker
import dev.bonki.bonkiactions.data.UpdateInfo
import dev.bonki.bonkiactions.theme.BonkiActionsTheme
import dev.bonki.bonkiactions.theme.resolveColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class UpdatePhase { Idle, Checking, Ready, Downloading, Installing, Error }

@Composable
private fun UpdateShell(
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    BackHandler(onBack = onBack)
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
                    text = "App update",
                    style = ty.titleLargeEmphasized,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
        },
    ) { innerPadding ->
        ContentSheet(innerPadding = innerPadding) { contentPadding ->
            val direction = LocalLayoutDirection.current
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = contentPadding.calculateStartPadding(direction) + 12.dp,
                            end = contentPadding.calculateEndPadding(direction) + 12.dp,
                            top = contentPadding.calculateTopPadding() + 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 110.dp,
                        ),
            ) {
                content(contentPadding)
            }
        }
    }
}

/** Update page: checks the latest release, downloads the APK and opens the Android installer. */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion =
        remember {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }.getOrDefault("")
        }
    var phase by remember { mutableStateOf(UpdatePhase.Idle) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun check() {
        if (phase == UpdatePhase.Checking || phase == UpdatePhase.Downloading) return
        scope.launch {
            phase = UpdatePhase.Checking
            error = null
            message = ""
            val result = UpdateChecker.latest()
            if (result == null) {
                phase = UpdatePhase.Error
                error = "Could not read the latest release. Check your internet connection and try again."
            } else {
                info = result
                phase = UpdatePhase.Ready
            }
        }
    }

    LaunchedEffect(Unit) { check() }

    UpdateShell(onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                        color = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("v", style = ty.titleLargeEmphasized)
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("GitActions", style = ty.titleMediumEmphasized, color = cs.onSurface)
                        Text(
                            "Installed version ${currentVersion.ifBlank { "1.0.0" }}",
                            style = ty.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            when (phase) {
                UpdatePhase.Checking -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            "Checking github.com for the latest release…",
                            style = ty.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }
                UpdatePhase.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    ) {
                        Text(error ?: "Update check failed.", style = ty.bodyMedium, modifier = Modifier.padding(14.dp))
                    }
                    Button(onClick = ::check, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                }
                UpdatePhase.Ready -> {
                    val latest = info
                    val newer = latest != null && UpdateChecker.isNewer(latest.version, currentVersion)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = if (newer) cs.primaryContainer else cs.surfaceContainerHigh,
                        contentColor = if (newer) cs.onPrimaryContainer else cs.onSurface,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (newer) "New version ${latest?.version} is ready" else "You have the latest version",
                                style = ty.titleMediumEmphasized,
                            )
                            Text(
                                if (newer) {
                                    "Installed: $currentVersion · Latest: ${latest?.version}"
                                } else {
                                    "Installed: $currentVersion · Latest: ${latest?.version}"
                                },
                                style = ty.bodyMedium,
                            )
                            if (newer && latest != null) {
                                Text(
                                    "The APK downloads from the GitActions GitHub release. Android then asks you to confirm the install.",
                                    style = ty.bodySmall,
                                )
                            }
                        }
                    }
                    if (newer && latest != null) {
                        if (latest.apkUrl == null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = cs.surfaceContainerHigh,
                            ) {
                                Text(
                                    "This release has no APK file. Open the release page in a browser.",
                                    style = ty.bodyMedium,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        phase = UpdatePhase.Downloading
                                        message = "Starting download…"
                                        val file =
                                            downloadApk(context, latest.apkUrl) { text -> message = text }
                                        if (file == null) {
                                            phase = UpdatePhase.Error
                                            error = "The download failed. Check your internet connection and try again."
                                        } else {
                                            phase = UpdatePhase.Installing
                                            val opened = installApk(context, file)
                                            if (opened) {
                                                message = "Follow the Android install prompt. " +
                                                    "If Android asks, allow installs from GitActions."
                                                phase = UpdatePhase.Ready
                                            } else {
                                                message = "Allow installs from GitActions in Settings, " +
                                                    "then tap Download and install again."
                                                phase = UpdatePhase.Ready
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Download and install v${latest.version}") }
                        }
                        TextButton(onClick = ::check, modifier = Modifier.fillMaxWidth()) { Text("Check again") }
                    } else {
                        Button(onClick = ::check, modifier = Modifier.fillMaxWidth()) { Text("Check again") }
                    }
                }
                UpdatePhase.Downloading, UpdatePhase.Installing -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cs.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                message.ifBlank { "Downloading…" },
                                style = ty.bodyMedium,
                                color = cs.onSurface,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }
                UpdatePhase.Idle -> Unit
            }

            if (message.isNotBlank() && (phase == UpdatePhase.Installing || phase == UpdatePhase.Ready)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = cs.surfaceContainerHigh,
                ) {
                    Text(message, style = ty.bodyMedium, color = cs.onSurface, modifier = Modifier.padding(14.dp))
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = cs.surfaceContainerHigh,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("How updates work", style = ty.titleSmallEmphasized, color = cs.primary)
                    Text(
                        "GitActions reads the newest release on github.com/MockUpToLive/Project. " +
                            "It needs no GitHub account. The APK comes from the same public release page.",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Downloads the APK to the app download folder and returns the file, or null on failure. */
private suspend fun downloadApk(
    context: Context,
    url: String,
    onProgress: (String) -> Unit,
): File? =
    withContext(Dispatchers.IO) {
        runCatching {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return@runCatching null
            dir.mkdirs()
            val file = File(dir, "GitActions-update.apk")
            if (file.exists()) file.delete()
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request =
                DownloadManager.Request(Uri.parse(url))
                    .setTitle("GitActions update")
                    .setDescription("Downloading the new version")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setMimeType("application/vnd.android.package-archive")
                    .setDestinationUri(Uri.fromFile(file))
            val id = manager.enqueue(request)
            val query = DownloadManager.Query().setFilterById(id)
            while (true) {
                var done = false
                var failed = false
                var bytes = 0L
                var total = 0L
                manager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        if (status == DownloadManager.STATUS_SUCCESSFUL) done = true
                        if (status == DownloadManager.STATUS_FAILED) failed = true
                    }
                }
                if (done) break
                if (failed) return@runCatching null
                onProgress(if (total > 0) "Downloading… ${(bytes * 100 / total)}%" else "Downloading…")
                delay(400)
            }
            if (file.exists() && file.length() > 0) file else null
        }.getOrNull()
    }

/**
 * Opens the Android installer for [file]. Returns false when the user first needs to allow
 * installs from this app in Settings; this function opens that settings page in that case.
 */
private fun installApk(
    context: Context,
    file: File,
): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
