package com.garminwidgets.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.garminwidgets.app.MainActivity
import com.garminwidgets.app.data.Formatters
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SecureStore

class DashboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DashboardWidget()
}

class DashboardWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = SecureStore(context).getSnapshot()
        provideContent {
            DashboardWidgetContent(snapshot)
        }
    }
}

@Composable
private fun DashboardWidgetContent(snapshot: GarminSnapshot?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.CardBg)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        WidgetHeader(title = "GARMIN DAILY", snapshot = snapshot)
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (snapshot == null || !snapshot.hasAnyMetric) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = snapshot?.lastError ?: "Tap to add your Garmin Personal API key",
                    style = TextStyle(color = WidgetColors.TextSecondary, fontSize = 12.sp),
                )
            }
            return@Column
        }

        // Sleep section
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "SLEEP",
                    style = TextStyle(
                        color = WidgetColors.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = Formatters.durationHoursMinutes(snapshot.sleep.totalSleepSeconds),
                    style = TextStyle(
                        color = WidgetColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            snapshot.sleep.sleepScore?.let { score ->
                Box(
                    modifier = GlanceModifier
                        .background(WidgetColors.AccentPill)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "Score $score",
                        style = TextStyle(
                            color = WidgetColors.SleepLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        SleepStageBar(snapshot.sleep)
        Spacer(modifier = GlanceModifier.height(10.dp))

        // Bottom 3-column vitals strip
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            val bb = snapshot.bodyBattery
            val bbSub = if (bb.charged != null && bb.drained != null) "+${bb.charged} -${bb.drained}" else "Energy"
            MetricTile(
                label = "BODY BAT",
                value = bb.current?.toString() ?: "--",
                subtitle = bbSub,
                accent = WidgetColors.BodyBattery,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val st = snapshot.stress
            MetricTile(
                label = "STRESS",
                value = st.displayLevel?.toString() ?: "--",
                subtitle = Formatters.stressCategory(st.displayLevel),
                accent = WidgetColors.forStress(st.displayLevel),
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val hr = snapshot.heartRate
            val hrMain = hr.resting?.toString() ?: hr.current?.toString() ?: "--"
            val hrSub = if (hr.resting != null && hr.current != null) "RHR • ${hr.current}" else "RHR bpm"
            MetricTile(
                label = "HEART",
                value = hrMain,
                subtitle = hrSub,
                accent = WidgetColors.HeartRate,
                modifier = GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    accent: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(
        modifier = modifier
            .background(WidgetColors.TileBg)
            .cornerRadius(12.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = WidgetColors.TextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = accent,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = subtitle,
            style = TextStyle(
                color = WidgetColors.TextSecondary,
                fontSize = 10.sp,
            ),
            maxLines = 1,
        )
    }
}
