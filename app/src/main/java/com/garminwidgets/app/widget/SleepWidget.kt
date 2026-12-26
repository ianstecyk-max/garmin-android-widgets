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

class SleepWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SleepWidget()
}

class SleepWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = SecureStore(context).getSnapshot()
        provideContent {
            SleepWidgetContent(snapshot)
        }
    }
}

@Composable
private fun SleepWidgetContent(snapshot: GarminSnapshot?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.CardBg)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        WidgetHeader(title = "GARMIN SLEEP", snapshot = snapshot)
        Spacer(modifier = GlanceModifier.height(8.dp))

        val sleep = snapshot?.sleep
        if (sleep == null || !sleep.hasData) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = snapshot?.lastError ?: "No sleep data yet — tap to configure",
                    style = TextStyle(color = WidgetColors.TextSecondary, fontSize = 12.sp),
                )
            }
            return@Column
        }

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = Formatters.durationHoursMinutes(sleep.totalSleepSeconds),
                style = TextStyle(
                    color = WidgetColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = sleep.sleepScore?.let { "$it / 100" } ?: "--",
                    style = TextStyle(
                        color = WidgetColors.SleepLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = Formatters.sleepQualityLabel(sleep.sleepScore, sleep.sleepQuality),
                    style = TextStyle(
                        color = WidgetColors.TextSecondary,
                        fontSize = 10.sp,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))
        SleepStageBar(sleep)
        Spacer(modifier = GlanceModifier.height(10.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            StageStat("Deep", Formatters.durationHoursMinutes(sleep.deepSleepSeconds), WidgetColors.SleepDeep, GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(4.dp))
            StageStat("Light", Formatters.durationHoursMinutes(sleep.lightSleepSeconds), WidgetColors.SleepLight, GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(4.dp))
            StageStat("REM", Formatters.durationHoursMinutes(sleep.remSleepSeconds), WidgetColors.SleepRem, GlanceModifier.defaultWeight())
            Spacer(modifier = GlanceModifier.width(4.dp))
            StageStat("Awake", Formatters.durationHoursMinutes(sleep.awakeSleepSeconds), WidgetColors.SleepAwake, GlanceModifier.defaultWeight())
        }
    }
}

@Composable
private fun StageStat(
    label: String,
    value: String,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(
        modifier = modifier
            .background(WidgetColors.TileBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = TextStyle(color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = value,
            style = TextStyle(color = WidgetColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}
