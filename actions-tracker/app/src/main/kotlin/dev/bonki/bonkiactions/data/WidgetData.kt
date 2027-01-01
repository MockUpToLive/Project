package dev.bonki.bonkiactions.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.bonki.bonkiactions.widget.GitActionsRunWidget
import dev.bonki.bonkiactions.widget.GitActionsStatusWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the home screen widgets show. Saved on the device, filled by the app and by the worker. */
data class WidgetSnapshot(
    val login: String = "",
    val repos: Int = 0,
    val passed: Int = 0,
    val failed: Int = 0,
    val active: Int = 0,
    val latestRepo: String = "",
    val latestRun: String = "",
    val latestState: String = "",
    val latestWhen: String = "",
    val accountCount: Int = 0,
)

/** Stores the widget snapshot and tells both widgets to redraw. */
object WidgetData {
    private const val PREFS = "bonki_actions_widget"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, snapshot: WidgetSnapshot) {
        prefs(context)
            .edit()
            .putString("login", snapshot.login)
            .putInt("repos", snapshot.repos)
            .putInt("passed", snapshot.passed)
            .putInt("failed", snapshot.failed)
            .putInt("active", snapshot.active)
            .putString("latest_repo", snapshot.latestRepo)
            .putString("latest_run", snapshot.latestRun)
            .putString("latest_state", snapshot.latestState)
            .putString("latest_when", snapshot.latestWhen)
            .putInt("account_count", snapshot.accountCount)
            .apply()
    }

    fun load(context: Context): WidgetSnapshot {
        val p = prefs(context)
        return WidgetSnapshot(
            login = p.getString("login", "") ?: "",
            repos = p.getInt("repos", 0),
            passed = p.getInt("passed", 0),
            failed = p.getInt("failed", 0),
            active = p.getInt("active", 0),
            latestRepo = p.getString("latest_repo", "") ?: "",
            latestRun = p.getString("latest_run", "") ?: "",
            latestState = p.getString("latest_state", "") ?: "",
            latestWhen = p.getString("latest_when", "") ?: "",
            accountCount = p.getInt("account_count", 0),
        )
    }

    fun updateWidgets(context: Context) {
        GitActionsStatusWidget.update(context)
        GitActionsRunWidget.update(context)
    }

    /** Starts a background refresh when the user taps Refresh on a widget. */
    fun refreshAsync(context: Context) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request =
            OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
                .setConstraints(constraints)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("bonki_widget_refresh", ExistingWorkPolicy.REPLACE, request)
    }
}

/** Builds a snapshot from the first tracked account and redraws the widgets. */
suspend fun refreshWidgetSnapshot(context: Context) {
    GitHubApi.init(context)
    val store = SettingsStore(context)
    GitHubApi.setSessionCookie(store.sessionCookie)
    val accounts = store.accounts
    if (accounts.isEmpty()) {
        WidgetData.save(context, WidgetSnapshot(accountCount = 0))
        WidgetData.updateWidgets(context)
        return
    }
    val login = accounts.first()
    try {
        val repos = withContext(Dispatchers.IO) { GitHubApi.getRepos(login) }
        var passed = 0
        var failed = 0
        var active = 0
        var latestRepo = ""
        var latest: WorkflowRun? = null
        for (repo in repos.take(6)) {
            val (run, _) =
                try {
                    withContext(Dispatchers.IO) { GitHubApi.getLatestRun(login, repo.name) }
                } catch (e: Exception) {
                    continue
                }
            if (run == null) continue
            when (run.state) {
                RunState.Success -> passed++
                RunState.Failure -> failed++
                RunState.Running, RunState.Queued -> active++
                else -> Unit
            }
            val stamp = run.updatedAt.ifBlank { run.createdAt }
            if (latest == null || stamp > latest.updatedAt.ifBlank { latest.createdAt }) {
                latest = run
                latestRepo = repo.name
            }
        }
        val top = latest
        WidgetData.save(
            context,
            WidgetSnapshot(
                login = login,
                repos = repos.size,
                passed = passed,
                failed = failed,
                active = active,
                latestRepo = latestRepo,
                latestRun = top?.name.orEmpty(),
                latestState = top?.state?.label.orEmpty(),
                latestWhen = relativeTime(top?.updatedAt?.ifBlank { top.createdAt.orEmpty() }),
                accountCount = accounts.size,
            ),
        )
    } catch (e: Exception) {
        // Keep the old snapshot when the network is down.
    }
    WidgetData.updateWidgets(context)
}

/** One-time worker for the widget Refresh button. */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        refreshWidgetSnapshot(applicationContext)
        return Result.success()
    }
}
