package com.garminwidgets.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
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
import com.garminwidgets.app.R
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SleepMetrics
import com.garminwidgets.app.sync.SyncScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pink & Blue Neon theme matching dark glassy surfaces with hot-pink (#FF2A85)
 * and electric-cyan (#00E5FF) accents.
 */
object WidgetColors {
    val TextPrimary = ColorProvider(Color(0xFFF8FAFC))
    val TextSecondary = ColorProvider(Color(0xFFB8C4E0))
    val TextMuted = ColorProvider(Color(0xFF8A94B8))

    val NeonPink = ColorProvider(Color(0xFFFF2A85))
    val NeonPinkSoft = ColorProvider(Color(0xFFFF70B8))
    val NeonCyan = ColorProvider(Color(0xFF00E5FF))
    val NeonBlue = ColorProvider(Color(0xFF2979FF))
    val NeonViolet = ColorProvider(Color(0xFFD946EF))

    val SleepDeep = NeonBlue
    val SleepLight = NeonCyan
    val SleepRem = NeonPink
    val SleepAwake = NeonViolet

    val BodyBattery = NeonCyan
    val StressRest = ColorProvider(Color(0xFF00F5D4))
    val StressLow = NeonCyan
    val StressMed = NeonViolet
    val StressHigh = NeonPink
    val HeartRate = NeonPink
    val Steps = NeonBlue
    val Hrv = NeonViolet
    val Calories = NeonPinkSoft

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
                color = WidgetColors.NeonCyan,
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
                .background(ImageProvider(R.drawable.widget_neon_tile_bg))
                .clickable(actionRunCallback<RefreshWidgetAction>())
                .padding(horizontal = 7.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "↻",
                style = TextStyle(
                    color = WidgetColors.NeonPinkSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

/**
 * Renders a crisp, pixel-accurate proportional sleep stage bar (Deep / Light / REM / Awake)
 * as a rounded pill Bitmap so all 4 stages always display accurately (bypassing RemoteViews' 10-child Row limit).
 */
@Composable
fun SleepStageBar(sleep: SleepMetrics) {
    val bitmap = renderSleepStageBitmap(sleep)
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = "Sleep stages bar",
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(7.dp),
    )
}

/**
 * Renders a glowing pink-to-cyan progress bar for Body Battery (0..100).
 */
@Composable
fun BodyBatteryBar(level: Int?) {
    val bitmap = renderNeonProgressBitmap(percent = (level ?: 0).coerceIn(0, 100) / 100f)
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = "Body Battery bar",
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(6.dp),
    )
}

private fun renderSleepStageBitmap(sleep: SleepMetrics): Bitmap {
    val w = 600
    val h = 16
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val clipPath = Path().apply {
        addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, Path.Direction.CW)
    }
    canvas.clipPath(clipPath)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val deep = (sleep.deepSleepSeconds ?: 0).coerceAtLeast(0)
    val light = (sleep.lightSleepSeconds ?: 0).coerceAtLeast(0)
    val rem = (sleep.remSleepSeconds ?: 0).coerceAtLeast(0)
    val awake = (sleep.awakeSleepSeconds ?: 0).coerceAtLeast(0)
    val total = (deep + light + rem + awake).toFloat()

    if (total <= 0f) {
        paint.color = 0xFF1F1A38.toInt()
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        return bmp
    }

    val segments = listOf(
        deep to 0xFF2979FF.toInt(),
        light to 0xFF00E5FF.toInt(),
        rem to 0xFFFF2A85.toInt(),
        awake to 0xFFD946EF.toInt(),
    )

    var x = 0f
    segments.forEach { (sec, colorInt) ->
        if (sec > 0) {
            val segW = (sec / total) * w
            paint.color = colorInt
            canvas.drawRect(x, 0f, (x + segW).coerceAtMost(w.toFloat()), h.toFloat(), paint)
            x += segW
        }
    }
    return bmp
}

private fun renderNeonProgressBitmap(percent: Float): Bitmap {
    val w = 600
    val h = 14
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val radius = h / 2f

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1F1A38.toInt()
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, bgPaint)

    val fillW = (w * percent.coerceIn(0f, 1f)).coerceAtLeast(if (percent > 0f) h.toFloat() else 0f)
    if (fillW > 0f) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                0f,
                intArrayOf(0xFFFF2A85.toInt(), 0xFF8B2CF5.toInt(), 0xFF00E5FF.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, fillW, h.toFloat()), radius, radius, fillPaint)
    }
    return bmp
}
