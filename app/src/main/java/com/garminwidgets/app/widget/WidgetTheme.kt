package com.garminwidgets.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.garminwidgets.app.MainActivity
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SleepMetrics
import com.garminwidgets.app.sync.SyncScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object WidgetColors {
    val CardBg = ColorProvider(Color(0xFF0E1726))
    val TileBg = ColorProvider(Color(0xFF172338))
    val TextPrimary = ColorProvider(Color(0xFFF8FAFC))
    val TextSecondary = ColorProvider(Color(0xFF94A3B8))
    val TextMuted = ColorProvider(Color(0xFF64748B))

    val SleepDeep = ColorProvider(Color(0xFF3B82F6))
    val SleepLight = ColorProvider(Color(0xFF38BDF8))
    val SleepRem = ColorProvider(Color(0xFFC084FC))
    val SleepAwake = ColorProvider(Color(0xFFF59E0B))
    val SleepEmpty = ColorProvider(Color(0xFF26354D))

    val BodyBattery = ColorProvider(Color(0xFF38BDF8))
    val StressRest = ColorProvider(Color(0xFF34D399))
    val StressLow = ColorProvider(Color(0xFF38BDF8))
    val StressMed = ColorProvider(Color(0xFFFB923C))
    val StressHigh = ColorProvider(Color(0xFFF87171))
    val HeartRate = ColorProvider(Color(0xFFFB7185))
    val AccentPill = ColorProvider(Color(0xFF1E3A5F))

    fun forStress(level: Int?): ColorProvider = when {
        level == null -> TextSecondary
        level <= 25 -> StressRest
        level <= 50 -> StressLow
        level <= 75 -> StressMed
        else -> StressHigh
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        SyncScheduler.triggerImmediateSync(context)
    }
}

@Composable
fun WidgetHeader(
    title: String,
    snapshot: GarminSnapshot?,
) {
    val subtitle = when {
        snapshot == null -> "Tap to set up"
        snapshot.isDemo -> "DEMO"
        snapshot.syncedAtEpochMs > 0L -> {
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            fmt.format(Date(snapshot.syncedAtEpochMs))
        }
        else -> ""
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = WidgetColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = TextStyle(
                    color = WidgetColors.TextMuted,
                    fontSize = 10.sp,
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        Box(
            modifier = GlanceModifier
                .background(WidgetColors.TileBg)
                .cornerRadius(8.dp)
                .clickable(actionRunCallback<RefreshWidgetAction>())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "↻",
                style = TextStyle(
                    color = WidgetColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

/**
 * Renders a 20-segment proportional sleep stage bar (Deep / Light / REM / Awake)
 * using Glance's equal-weight Row segments so it scales cleanly on any launcher grid.
 */
@Composable
fun SleepStageBar(sleep: SleepMetrics) {
    val deep = (sleep.deepSleepSeconds ?: 0).coerceAtLeast(0)
    val light = (sleep.lightSleepSeconds ?: 0).coerceAtLeast(0)
    val rem = (sleep.remSleepSeconds ?: 0).coerceAtLeast(0)
    val awake = (sleep.awakeSleepSeconds ?: 0).coerceAtLeast(0)
    val total = deep + light + rem + awake

    val totalSlots = 20
    val colors: List<ColorProvider> = if (total <= 0) {
        List(totalSlots) { WidgetColors.SleepEmpty }
    } else {
        val deepSlots = ((deep.toFloat() / total) * totalSlots).roundToInt().coerceIn(0, totalSlots)
        val remSlots = ((rem.toFloat() / total) * totalSlots).roundToInt().coerceIn(0, totalSlots - deepSlots)
        val awakeSlots = ((awake.toFloat() / total) * totalSlots).roundToInt()
            .coerceIn(0, totalSlots - deepSlots - remSlots)
        val lightSlots = (totalSlots - deepSlots - remSlots - awakeSlots).coerceAtLeast(0)

        buildList {
            repeat(deepSlots) { add(WidgetColors.SleepDeep) }
            repeat(lightSlots) { add(WidgetColors.SleepLight) }
            repeat(remSlots) { add(WidgetColors.SleepRem) }
            repeat(awakeSlots) { add(WidgetColors.SleepAwake) }
        }
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(6.dp)
            .cornerRadius(3.dp),
    ) {
        colors.forEach { slotColor ->
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(6.dp)
                    .background(slotColor),
            ) {}
        }
    }
}
