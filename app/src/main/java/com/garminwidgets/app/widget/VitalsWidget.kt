package com.garminwidgets.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import com.garminwidgets.app.R
import com.garminwidgets.app.data.Formatters
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SecureStore

class VitalsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VitalsWidget()
}

class VitalsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = SecureStore(context).getSnapshot()
        provideContent {
            VitalsWidgetContent(snapshot)
        }
    }
}

@Composable
private fun VitalsWidgetContent(snapshot: GarminSnapshot?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_neon_bg))
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        WidgetHeader(title = "GARMIN VITALS", snapshot = snapshot)
        Spacer(modifier = GlanceModifier.height(6.dp))

        if (snapshot == null || !snapshot.hasAnyMetric) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Tap to set up Garmin API key",
                    style = TextStyle(color = WidgetColors.TextSecondary, fontSize = 11.sp),
                )
            }
            return@Column
        }

        // Neon Body Battery bar across the top
        BodyBatteryBar(snapshot.bodyBattery.current)
        Spacer(modifier = GlanceModifier.height(8.dp))

        // Row 1: Body Battery, Stress, Heart Rate
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            val bb = snapshot.bodyBattery
            val bbSub = when {
                bb.charged != null && bb.drained != null -> "+${bb.charged} -${bb.drained}"
                bb.highest != null -> "Hi ${bb.highest}"
                else -> "Energy"
            }
            VitalChip(
                label = "BODY BAT",
                value = bb.current?.toString() ?: "--",
                sub = bbSub,
                color = WidgetColors.BodyBattery,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val st = snapshot.stress
            VitalChip(
                label = "STRESS",
                value = st.displayLevel?.toString() ?: "--",
                sub = Formatters.stressCategory(st.displayLevel),
                color = WidgetColors.forStress(st.displayLevel),
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val hr = snapshot.heartRate
            VitalChip(
                label = "RHR / HR",
                value = hr.resting?.toString() ?: hr.current?.toString() ?: "--",
                sub = hr.current?.let { "Now $it" } ?: "bpm",
                color = WidgetColors.HeartRate,
                modifier = GlanceModifier.defaultWeight(),
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Row 2: Steps, HRV, Active Calories (or HR Min-Max fallback)
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            val act = snapshot.activity
            VitalChip(
                label = "STEPS",
                value = Formatters.compactNumber(act.steps),
                sub = act.stepGoal?.let { "Goal ${Formatters.compactNumber(it)}" } ?: "Today",
                color = WidgetColors.Steps,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val hrv = snapshot.hrv
            VitalChip(
                label = "HRV",
                value = hrv.lastNightAvg?.toString() ?: hrv.weeklyAvg?.toString() ?: "--",
                sub = Formatters.hrvStatusLabel(hrv.status),
                color = WidgetColors.Hrv,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))

            val hr = snapshot.heartRate
            val thirdLabel = if (act.activeCalories != null) "ACTIVE" else "HR RANGE"
            val thirdValue = act.activeCalories?.toString()
                ?: if (hr.min != null && hr.max != null) "${hr.min}-${hr.max}" else "--"
            val thirdSub = if (act.activeCalories != null) "kcal" else "min-max"
            VitalChip(
                label = thirdLabel,
                value = thirdValue,
                sub = thirdSub,
                color = WidgetColors.Calories,
                modifier = GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun VitalChip(
    label: String,
    value: String,
    sub: String,
    color: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_neon_tile_bg))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = TextStyle(color = WidgetColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            text = value,
            style = TextStyle(color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        if (sub.isNotEmpty()) {
            Text(
                text = sub,
                style = TextStyle(color = WidgetColors.TextSecondary, fontSize = 9.sp),
                maxLines = 1,
            )
        }
    }
}
