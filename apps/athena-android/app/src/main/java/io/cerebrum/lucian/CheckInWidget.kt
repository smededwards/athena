package io.cerebrum.lucian

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews

class CheckInWidget : AppWidgetProvider() {
    companion object {
        private val routes = listOf("checkin" to "Mood Check-In", "meds" to "Medication Check-In",
            "habits" to "Habit Check-In", "heart" to "Heart Symptoms")

        private fun render(context: Context, manager: AppWidgetManager, id: Int, advance: Boolean = false) {
            val prefs = context.getSharedPreferences("checkin_widget", Context.MODE_PRIVATE)
            val index = (prefs.getInt(id.toString(), 0) + if (advance) 1 else 0) % routes.size
            prefs.edit().putInt(id.toString(), index).apply()
            val (route, label) = routes[index]
            val views = RemoteViews(context.packageName, R.layout.checkin_widget)
            views.setTextViewText(R.id.widget_title, label)
            val next = Intent(context, CheckInWidget::class.java).setAction("io.cerebrum.lucian.NEXT_CHECKIN")
                .setData(Uri.parse("athena-widget:$id")).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            views.setOnClickPendingIntent(R.id.widget_next, PendingIntent.getBroadcast(context, id, next,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            val open = Intent(context, MainActivity::class.java).setAction("io.cerebrum.lucian.OPEN_CHECKIN")
                .setData(Uri.parse("athena-widget:open:$id")).putExtra("route", route)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            views.setOnClickPendingIntent(R.id.widget_open, PendingIntent.getActivity(context, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            manager.updateAppWidget(id, views)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "io.cerebrum.lucian.NEXT_CHECKIN") {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            val manager = AppWidgetManager.getInstance(context)
            if (id in manager.getAppWidgetIds(ComponentName(context, CheckInWidget::class.java))) render(context, manager, id, true)
        }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = context.getSharedPreferences("checkin_widget", Context.MODE_PRIVATE).edit()
        ids.forEach { edit.remove(it.toString()) }
        edit.apply()
    }
}
