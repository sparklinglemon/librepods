/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package me.kavishdevar.librepods.presentation.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.app.LibrePodsIntents
import me.kavishdevar.librepods.presentation.activities.MainActivity
import me.kavishdevar.librepods.services.LibrePodsService

/** A 2x1 widget with a battery ring for each earbud and the case. */
class StatusWidget : AppWidgetProvider() {
    enum class Part(val ring: Int, val icon: Int, val label: Int) {
        LEFT(R.id.status_widget_left_ring, R.id.status_widget_left_icon, R.string.left),
        RIGHT(R.id.status_widget_right_ring, R.id.status_widget_right_icon, R.string.right),
        CASE(R.id.status_widget_case_ring, R.id.status_widget_case_icon, R.string.case_alt)
    }

    data class Charge(val level: Int, val charging: Boolean)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, render(context, emptyMap()))
        // The service only runs while it can see devices; without it the empty rings are already correct.
        runCatching {
            context.startService(Intent(context, LibrePodsService::class.java).setAction(LibrePodsIntents.ACTION_REFRESH_WIDGETS))
        }
    }

    companion object {
        private const val LOW = 15

        /** Parts missing from [charges] show an empty ring, such as an earbud the AirPods cannot see. */
        fun update(context: Context, charges: Map<Part, Charge>) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StatusWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, render(context, charges))
        }

        private fun render(context: Context, charges: Map<Part, Charge>): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.status_widget)
            views.setOnClickPendingIntent(
                android.R.id.background,
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            val description = Part.entries.joinToString(", ") { part ->
                val charge = charges[part]
                views.setProgressBar(part.ring, 100, charge?.level ?: 0, false)
                views.setColorStateList(
                    part.ring, "setProgressTintList",
                    when {
                        charge?.charging == true -> R.color.status_widget_charging
                        charge != null && charge.level <= LOW -> R.color.status_widget_low
                        else -> R.color.status_widget_ring
                    }
                )
                views.setInt(part.icon, "setImageAlpha", if (charge == null) 97 else 255)
                val label = context.getString(part.label)
                if (charge == null) label else context.getString(R.string.lp_battery_level, label, charge.level)
            }
            views.setContentDescription(
                android.R.id.background,
                if (charges.isEmpty()) context.getString(R.string.lp_not_connected) else description
            )
            return views
        }
    }
}
