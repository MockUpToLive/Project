package dev.bonki.bonkiactions.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.bonki.bonkiactions.MainActivity
import dev.bonki.bonkiactions.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Local notifications for finished workflow runs. No server, no push service. */
object WorkflowNotifications {
    private const val WORK_NAME = "bonki_workflow_run_checks"

    /** Delay between two checks. Android limits periodic work to 15 minutes, so one-time work chains itself. */
    const val CHECK_INTERVAL_MINUTES = 1L

    fun schedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request =
            OneTimeWorkRequestBuilder<WorkflowCheckWorker>()
                .setConstraints(constraints)
                .setInitialDelay(CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES)
                .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(CHANNEL_ID, "Workflow runs", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Alerts when a tracked workflow run finishes"
            }
        manager.createNotificationChannel(channel)
    }

    fun notifyRunFinished(
        context: Context,
        owner: String,
        repo: String,
        run: WorkflowRun,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val passed = run.state == RunState.Success
        val title = if (passed) "Workflow passed in $owner/$repo" else "Workflow failed in $owner/$repo"
        val text = "${run.name} · #${run.runNumber} · ${run.branch} · ${run.state.label}"
        val intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_account", owner)
            }
        val pending =
            PendingIntent.getActivity(
                context,
                run.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_check_circle_filled)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
        try {
            NotificationManagerCompat.from(context).notify(run.id.hashCode(), notification)
        } catch (e: SecurityException) {
            // The permission was removed while the worker ran; the next check skips quietly.
        }
    }

    const val CHANNEL_ID = "workflow_runs"
}

/**
 * Checks the latest run of the tracked accounts' most recently pushed repositories, every
 * minute, with public GitHub data only. A run counts as new when its id differs from the last
 * one seen; the first check only records the current ids, so it does not alert for old runs.
 * Each check queues the next one, 1 minute later.
 */
class WorkflowCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        GitHubApi.init(applicationContext)
        val store = SettingsStore(applicationContext)
        GitHubApi.setSessionCookie(store.sessionCookie)
        if (!store.notificationsEnabled) return Result.success()
        val accounts = store.accounts.take(3)
        val seen = store.seenRuns.toMutableMap()
        var changed = false
        for (login in accounts) {
            try {
                val repos = withContext(Dispatchers.IO) { GitHubApi.getRepos(login).take(6) }
                for (repo in repos) {
                    val (run, _) = withContext(Dispatchers.IO) { GitHubApi.getLatestRun(login, repo.name) }
                    if (run == null || !run.isFinished) continue
                    val key = "$login/${repo.name}"
                    val previous = seen[key]
                    seen[key] = run.id
                    changed = true
                    if (previous != null && previous != run.id) {
                        WorkflowNotifications.notifyRunFinished(applicationContext, login, repo.name, run)
                    }
                }
            } catch (e: Exception) {
                // Try the next account: one failure does not stop the others.
            }
        }
        if (changed) store.seenRuns = seen
        refreshWidgetSnapshot(applicationContext)
        // Queue the next check, 1 minute from now. This keeps the loop going after the app closes.
        WorkflowNotifications.schedule(applicationContext, store.notificationsEnabled && store.accounts.isNotEmpty())
        return Result.success()
    }
}
