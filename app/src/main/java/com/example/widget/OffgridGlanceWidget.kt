package com.example.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.OffgridMoods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class OffgridWidgetSnapshot(
    val streakDays: Int,
    val totalEntries: Int,
    val latestTitle: String,
    val latestDate: String,
    val latestSnippet: String,
    val latestMoodEmoji: String?
)

class OffgridGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            loadWidgetSnapshot(context)
        }
        provideContent {
            GlanceTheme {
                WidgetCardContent(context = context, snapshot = snapshot)
            }
        }
    }

    @Composable
    private fun WidgetCardContent(
        context: Context,
        snapshot: OffgridWidgetSnapshot
    ) {
        val writeIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_WIDGET_WRITE_TODAY
            putExtra(EXTRA_WIDGET_ACTION, ACTION_WIDGET_WRITE_TODAY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openLibraryIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_WIDGET_OPEN_LIBRARY
            putExtra(EXTRA_WIDGET_ACTION, ACTION_WIDGET_OPEN_LIBRARY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val containerModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .padding(14.dp)
                .clickable(actionStartActivity(openLibraryIntent))
        } else {
            GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity(openLibraryIntent))
        }

        Column(
            modifier = containerModifier,
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "OFFGRID",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = if (snapshot.streakDays > 0) "🔥 ${snapshot.streakDays}d streak" else "${snapshot.totalEntries} entries",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            val headerText = buildString {
                if (!snapshot.latestMoodEmoji.isNullOrBlank()) {
                    append(snapshot.latestMoodEmoji)
                    append(" ")
                }
                append(snapshot.latestTitle)
            }
            Text(
                text = headerText,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(3.dp))

            Text(
                text = snapshot.latestSnippet,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp
                ),
                maxLines = 2
            )

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (snapshot.latestDate.isNotBlank()) {
                    Text(
                        text = snapshot.latestDate,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Button(
                    text = "Write Today",
                    onClick = actionStartActivity(writeIntent)
                )
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = "offgrid_widget_action"
        const val ACTION_WIDGET_WRITE_TODAY = "com.aistudio.offgrid.WRITE_TODAY"
        const val ACTION_WIDGET_OPEN_LIBRARY = "com.aistudio.offgrid.OPEN_LIBRARY"

        suspend fun loadWidgetSnapshot(context: Context): OffgridWidgetSnapshot {
            return try {
                val db = AppDatabase.getDatabase(context)
                val entries = db.entryDao().getAllEntries().first()
                if (entries.isEmpty()) {
                    OffgridWidgetSnapshot(
                        streakDays = 0,
                        totalEntries = 0,
                        latestTitle = "Quiet Page Awaits",
                        latestDate = "",
                        latestSnippet = "Tap Write Today to record a private reflection.",
                        latestMoodEmoji = "✨"
                    )
                } else {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val byDate = entries.groupBy { it.date }
                    val cal = Calendar.getInstance()
                    var streak = 0
                    val todayKey = sdf.format(Date())
                    if (byDate.containsKey(todayKey)) {
                        streak++
                        cal.add(Calendar.DAY_OF_YEAR, -1)
                        while (byDate.containsKey(sdf.format(cal.time))) {
                            streak++
                            cal.add(Calendar.DAY_OF_YEAR, -1)
                        }
                    } else {
                        cal.add(Calendar.DAY_OF_YEAR, -1)
                        while (byDate.containsKey(sdf.format(cal.time))) {
                            streak++
                            cal.add(Calendar.DAY_OF_YEAR, -1)
                        }
                    }

                    val latest = entries.first()
                    val moodEmoji = OffgridMoods.findByIdOrLabel(latest.mood)?.emoji
                    OffgridWidgetSnapshot(
                        streakDays = streak,
                        totalEntries = entries.size,
                        latestTitle = latest.title.ifBlank { "Journal Reflection" },
                        latestDate = latest.date,
                        latestSnippet = latest.content.replace("\n", " ").trim()
                            .ifBlank { "Tap to continue writing in your journal." },
                        latestMoodEmoji = moodEmoji
                    )
                }
            } catch (_: Throwable) {
                OffgridWidgetSnapshot(
                    streakDays = 0,
                    totalEntries = 0,
                    latestTitle = "Offgrid Journal",
                    latestDate = "",
                    latestSnippet = "Tap Write Today to start writing privately.",
                    latestMoodEmoji = "✨"
                )
            }
        }

        suspend fun updateAllWidgets(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(OffgridGlanceWidget::class.java)
                val widget = OffgridGlanceWidget()
                ids.forEach { glanceId ->
                    widget.update(context, glanceId)
                }
            }
        }
    }
}

class OffgridGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OffgridGlanceWidget()
}
