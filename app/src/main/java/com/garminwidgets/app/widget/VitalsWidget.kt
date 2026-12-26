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

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            val bb = snapshot.bodyBattery
            VitalChip(
                label = "BODY BAT",
                value = bb.current?.toString() ?: "--",
                sub = bb.highest?.let { "Hi $it" } ?: "",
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
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = TextStyle(color = WidgetColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            text = value,
            style = TextStyle(color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        if (sub.isNotEmpty()) {
            Text(
                text = sub,
                style = TextStyle(color = WidgetColors.TextSecondary, fontSize = 10.sp),
                maxLines = 1,
            )
        }
    }
}
