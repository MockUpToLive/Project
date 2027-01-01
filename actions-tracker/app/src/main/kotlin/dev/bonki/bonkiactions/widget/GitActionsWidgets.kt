package dev.bonki.bonkiactions.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import dev.bonki.bonkiactions.MainActivity
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.data.WidgetData

private const val ACTION_REFRESH = "dev.bonki.bonkiactions.WIDGET_REFRESH"

private fun openAppIntent(context: Context): PendingIntent {
    val intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
    return PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun refreshIntent(context: Context, provider: Class<*>): PendingIntent {
    val intent = Intent(context, provider).setAction(ACTION_REFRESH)
    return PendingIntent.getBroadcast(
        context,
        1,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun stateColor(label: String): Int =
    when (label) {
        "Passed" -> Color.parseColor("#8FDC9F")
        "Failed" -> Color.parseColor("#FFB4AB")
        "Running", "Queued" -> Color.parseColor("#B4C5FF")
        "Cancelled", "Skipped" -> Color.parseColor("#C3C6D6")
        else -> Color.parseColor("#C3C6D6")
    }

/** Status widget: the tracked account, pass/fail/active counts and the latest run. */
class GitActionsStatusWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id -> render(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            WidgetData.refreshAsync(context)
            update(context)
        }
    }

    companion object {
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GitActionsStatusWidget::class.java))
            ids.forEach { id -> render(context, manager, id) }
        }

        private fun render(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
        ) {
            val snap = WidgetData.load(context)
            val views = RemoteViews(context.packageName, R.layout.widget_status)
            views.setTextViewText(
                R.id.widget_account,
                if (snap.login.isNotBlank()) "@${snap.login}" else "No tracked account",
            )
            views.setTextViewText(
                R.id.widget_repos,
                if (snap.accountCount > 1) "${snap.repos} repos · ${snap.accountCount} accounts" else "${snap.repos} repos",
            )
            views.setTextViewText(R.id.widget_passed, snap.passed.toString())
            views.setTextViewText(R.id.widget_failed, snap.failed.toString())
            views.setTextViewText(R.id.widget_active, snap.active.toString())
            if (snap.latestRun.isNotBlank()) {
                val repo = if (snap.latestRepo.isNotBlank()) "${snap.latestRepo} · " else ""
                views.setTextViewText(
                    R.id.widget_latest,
                    "$repo${snap.latestRun} · ${snap.latestState} ${if (snap.latestWhen.isNotBlank()) "· ${snap.latestWhen}" else ""}",
                )
            } else {
                views.setTextViewText(
                    R.id.widget_latest,
                    if (snap.login.isBlank()) "Tap to add an account" else "No workflow runs yet",
                )
            }
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context, GitActionsStatusWidget::class.java))
            manager.updateAppWidget(id, views)
        }
    }
}

/** Latest run widget: one compact card with the newest run and a way to open it. */
class GitActionsRunWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id -> render(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            WidgetData.refreshAsync(context)
            update(context)
        }
    }

    companion object {
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GitActionsRunWidget::class.java))
            ids.forEach { id -> render(context, manager, id) }
        }

        private fun render(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
        ) {
            val snap = WidgetData.load(context)
            val views = RemoteViews(context.packageName, R.layout.widget_run)
            if (snap.latestRun.isNotBlank()) {
                val repo = if (snap.latestRepo.isNotBlank()) "${snap.latestRepo} · " else ""
                views.setTextViewText(R.id.widget_run_title, "$repo${snap.latestRun}")
                views.setTextViewText(R.id.widget_run_subtitle, snap.latestState)
                views.setTextViewText(R.id.widget_run_time, snap.latestWhen.ifBlank { "now" })
                views.setTextColor(R.id.widget_run_subtitle, stateColor(snap.latestState))
            } else {
                views.setTextViewText(
                    R.id.widget_run_title,
                    if (snap.login.isBlank()) "Add a GitHub account" else "@${snap.login}",
                )
                views.setTextViewText(R.id.widget_run_subtitle, "No run yet")
                views.setTextViewText(R.id.widget_run_time, "Tap to open")
                views.setTextColor(R.id.widget_run_subtitle, Color.parseColor("#C3C6D6"))
            }
            views.setOnClickPendingIntent(R.id.widget_run_root, openAppIntent(context))
            views.setOnClickPendingIntent(R.id.widget_run_refresh, refreshIntent(context, GitActionsRunWidget::class.java))
            manager.updateAppWidget(id, views)
        }
    }
}
