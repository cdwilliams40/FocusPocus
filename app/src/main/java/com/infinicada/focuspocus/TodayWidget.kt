package com.infinicada.focuspocus

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import java.util.concurrent.Executors

/**
 * The Home Screen widget: the time left in the bank and today's goals. The
 * accessibility service refreshes it every minute the phone is in use, and
 * Android itself twice an hour. [TodayWidgetViews] draws it.
 */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        try {
            draw(context, manager, ids)
        } catch (e: Exception) {
            Log.e(TAG, "Widget not drawn", e)
        }
    }

    /** From Android 12 the launcher has every size already and picks another by itself. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) onUpdate(context, manager, intArrayOf(id))
    }

    companion object {
        private const val TAG = "TodayWidget"

        private val executor = Executors.newSingleThreadExecutor { task ->
            Thread(task, "today-widget").apply { isDaemon = true }
        }

        /** Redraws the widgets the user has placed; nothing to do without one. */
        fun refresh(context: Context) {
            try {
                val app = context.applicationContext ?: return
                val manager = AppWidgetManager.getInstance(app) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
                if (ids == null || ids.isEmpty()) return
                executor.execute {
                    try {
                        draw(app, manager, ids)
                    } catch (e: Exception) {
                        Log.e(TAG, "Widget not refreshed", e)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Widget not refreshed", e)
            }
        }

        private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val views = TodayWidgetViews(context)
            val fontScale = context.resources.configuration.fontScale
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.updateAppWidget(ids, RemoteViews(WidgetSize.entries.associate { size ->
                    SizeF(size.widthAt(fontScale), size.heightAt(fontScale)) to views.at(size)
                }))
                return
            }
            ids.forEach { id ->
                val options = manager.getAppWidgetOptions(id)
                fun size(width: String, height: String) =
                    WidgetSize.best(options.getInt(width), options.getInt(height), fontScale)
                val landscape = size(
                    AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                )
                val portrait = size(
                    AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                )
                manager.updateAppWidget(id, RemoteViews(views.at(landscape), views.at(portrait)))
            }
        }
    }
}
