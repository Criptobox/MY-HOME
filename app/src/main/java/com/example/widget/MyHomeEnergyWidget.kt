package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.TelemetrySnapshot

class MyHomeEnergyWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val batt = prefs.getString(KEY_BATT, "—%") ?: "—%"
        val solar = prefs.getString(KEY_SOLAR, "— W") ?: "— W"
        val grid = prefs.getString(KEY_GRID, "Red: —") ?: "Red: —"
        val status = prefs.getString(KEY_STATUS, "Sin vincular") ?: "Sin vincular"

        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id, batt, solar, grid, status)
        }
    }

    companion object {
        private const val PREFS_NAME = "my_home_widget_cache"
        private const val KEY_BATT = "batt"
        private const val KEY_SOLAR = "solar"
        private const val KEY_GRID = "grid"
        private const val KEY_STATUS = "status"

        fun updateFromSnapshot(context: Context, snapshot: TelemetrySnapshot?, statusText: String) {
            val batt = if (snapshot != null) "${snapshot.batterySocPercent}%" else "—%"
            val solar = if (snapshot != null) "${snapshot.pvPowerW} W" else "— W"
            val grid = if (snapshot != null) {
                if (snapshot.gridOnline) "Red: ${snapshot.gridPowerW} W" else "Red: Offline"
            } else "Red: —"

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_BATT, batt)
                .putString(KEY_SOLAR, solar)
                .putString(KEY_GRID, grid)
                .putString(KEY_STATUS, statusText)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MyHomeEnergyWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id ->
                updateSingleWidget(context, manager, id, batt, solar, grid, statusText)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            batt: String,
            solar: String,
            grid: String,
            status: String
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_my_home_energy).apply {
                setTextViewText(R.id.widget_battery_text, batt)
                setTextViewText(R.id.widget_solar_text, solar)
                setTextViewText(R.id.widget_grid_text, grid)
                setTextViewText(R.id.widget_status_text, status)

                val intent = Intent(context, MainActivity::class.java)
                val pending = PendingIntent.getActivity(
                    context,
                    widgetId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pending)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}
