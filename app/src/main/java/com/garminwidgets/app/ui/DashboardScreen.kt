package com.garminwidgets.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidgets.app.data.Formatters
import com.garminwidgets.app.data.GarminSnapshot
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val NeonPink = Color(0xFFFF2A85)
private val NeonPinkSoft = Color(0xFFFF70B8)
private val NeonCyan = Color(0xFF00E5FF)
private val NeonBlue = Color(0xFF2979FF)
private val NeonViolet = Color(0xFFD946EF)
private val NeonMint = Color(0xFF00F5D4)
private val CardFill = Color(0xFF0E0920)
private val TileFill = Color(0xFF171130)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFFB8C4E0)
private val TextMuted = Color(0xFF8A94B8)

private val NeonBorderBrush = Brush.linearGradient(
    colors = listOf(NeonPink, Color(0xFF8B2CF5), NeonCyan),
)

private val SubtleTileBorderBrush = Brush.linearGradient(
    colors = listOf(NeonPink.copy(alpha = 0.35f), NeonCyan.copy(alpha = 0.35f)),
)

@Composable
fun DashboardScreen(
    snapshot: GarminSnapshot?,
    selectedDate: LocalDate,
    isSyncing: Boolean,
    statusMessage: String?,
    hasApiKey: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSetup: () -> Unit,
    onLoadDemo: () -> Unit,
) {
    val today = LocalDate.now()
    val dateLabel = when (selectedDate) {
        today -> "Today • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}"
        today.minusDays(1) -> "Yesterday • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}"
        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Header + Date Switcher + Refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Garmin Dashboard",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                val syncedText = when {
                    snapshot == null -> "Not synced yet"
                    snapshot.isDemo -> "Demo Data"
                    snapshot.syncedAtEpochMs > 0L -> {
                        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
                        "Updated ${fmt.format(Date(snapshot.syncedAtEpochMs))}"
                    }
                    else -> ""
                }
                Text(text = syncedText, fontSize = 12.sp, color = TextMuted)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(TileFill)
                    .border(1.dp, SubtleTileBorderBrush, RoundedCornerShape(14.dp)),
            ) {
                IconButton(onClick = onRefresh, enabled = !isSyncing) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = NeonCyan,
                        )
                    } else {
                        Text("↻", color = NeonPinkSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Date switcher pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(TileFill)
                .border(1.dp, SubtleTileBorderBrush, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPreviousDay, enabled = !isSyncing && hasApiKey) {
                Text("‹", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (hasApiKey) NeonCyan else TextMuted)
            }
            Text(
                text = dateLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
            )
            IconButton(
                onClick = onNextDay,
                enabled = !isSyncing && hasApiKey && selectedDate.isBefore(today),
            ) {
                Text(
                    text = "›",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (hasApiKey && selectedDate.isBefore(today)) NeonCyan else TextMuted.copy(alpha = 0.4f),
                )
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Text(text = statusMessage, fontSize = 12.sp, color = NeonCyan)
        }

        if (snapshot == null || !snapshot.hasAnyMetric) {
            NeonCard {
                Text("No Garmin data yet", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    text = "Connect your free Garmin Personal API Key to pull live Sleep, Body Battery, Stress, Heart Rate, HRV, and Steps — or load Demo Data to explore.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onOpenSetup) { Text("Set Up API Key") }
                    OutlinedButton(onClick = onLoadDemo) { Text("Load Demo") }
                }
            }
            return@Column
        }

        // 1. SLEEP CARD
        SleepDetailCard(snapshot)

        // 2. BODY BATTERY CARD
        BodyBatteryDetailCard(snapshot)

        // 3. HEART RATE CARD
        HeartRateDetailCard(snapshot)

        // 4. STRESS CARD
        StressDetailCard(snapshot)

        // 5. ACTIVITY & HRV CARD
        ActivityAndHrvCard(snapshot)

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SleepDetailCard(snapshot: GarminSnapshot) {
    val sleep = snapshot.sleep
    NeonCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("SLEEP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                Text(
                    text = Formatters.durationHoursMinutes(sleep.totalSleepSeconds),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
            }
            sleep.sleepScore?.let { score ->
                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonPink.copy(alpha = 0.2f))
                            .border(1.dp, NeonPink, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "$score / 100",
                            color = NeonPinkSoft,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = Formatters.sleepQualityLabel(score, sleep.sleepQuality),
                        color = NeonCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Proportional stage bar
        val deep = (sleep.deepSleepSeconds ?: 0).coerceAtLeast(0)
        val light = (sleep.lightSleepSeconds ?: 0).coerceAtLeast(0)
        val rem = (sleep.remSleepSeconds ?: 0).coerceAtLeast(0)
        val awake = (sleep.awakeSleepSeconds ?: 0).coerceAtLeast(0)
        val total = (deep + light + rem + awake).coerceAtLeast(1)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF1F1A38)),
        ) {
            if (deep > 0) Box(Modifier.weight(deep.toFloat()).height(10.dp).background(NeonBlue))
            if (light > 0) Box(Modifier.weight(light.toFloat()).height(10.dp).background(NeonCyan))
            if (rem > 0) Box(Modifier.weight(rem.toFloat()).height(10.dp).background(NeonPink))
            if (awake > 0) Box(Modifier.weight(awake.toFloat()).height(10.dp).background(NeonViolet))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StageChip("Deep", Formatters.durationHoursMinutes(sleep.deepSleepSeconds), "${(deep * 100) / total}%", NeonBlue, Modifier.weight(1f))
            StageChip("Light", Formatters.durationHoursMinutes(sleep.lightSleepSeconds), "${(light * 100) / total}%", NeonCyan, Modifier.weight(1f))
            StageChip("REM", Formatters.durationHoursMinutes(sleep.remSleepSeconds), "${(rem * 100) / total}%", NeonPink, Modifier.weight(1f))
            StageChip("Awake", Formatters.durationHoursMinutes(sleep.awakeSleepSeconds), "${(awake * 100) / total}%", NeonViolet, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BodyBatteryDetailCard(snapshot: GarminSnapshot) {
    val bb = snapshot.bodyBattery
    NeonCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("BODY BATTERY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = bb.current?.toString() ?: "--",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan,
                    )
                    Text(
                        text = " / 100",
                        fontSize = 14.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("Charged", bb.charged?.let { "+$it" } ?: "--", NeonMint)
                MiniStat("Drained", bb.drained?.let { "-$it" } ?: "--", NeonPink)
            }
        }

        // Gradient progress bar
        val pct = ((bb.current ?: 0).coerceIn(0, 100)) / 100f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF1F1A38)),
        ) {
            if (pct > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(NeonBorderBrush),
                )
            }
        }

        if (bb.timeline.size >= 2) {
            NeonLineChart(
                values = bb.timeline,
                lineColor = NeonCyan,
                minOverride = 0f,
                maxOverride = 100f,
                modifier = Modifier.fillMaxWidth().height(90.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("High: ${bb.highest ?: "--"}", fontSize = 12.sp, color = TextSecondary)
            Text("Low: ${bb.lowest ?: "--"}", fontSize = 12.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun HeartRateDetailCard(snapshot: GarminSnapshot) {
    val hr = snapshot.heartRate
    NeonCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("HEART RATE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonPink)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = hr.resting?.toString() ?: hr.current?.toString() ?: "--",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonPink,
                    )
                    Text(
                        text = " bpm RHR",
                        fontSize = 13.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("Now", hr.current?.toString() ?: "--", NeonPinkSoft)
                MiniStat("Min", hr.min?.toString() ?: "--", NeonCyan)
                MiniStat("Max", hr.max?.toString() ?: "--", NeonViolet)
            }
        }

        if (hr.timeline.size >= 2) {
            NeonLineChart(
                values = hr.timeline,
                lineColor = NeonPink,
                minOverride = null,
                maxOverride = null,
                modifier = Modifier.fillMaxWidth().height(90.dp),
            )
        }
    }
}

@Composable
private fun StressDetailCard(snapshot: GarminSnapshot) {
    val st = snapshot.stress
    val level = st.displayLevel
    val stressColor = when {
        level == null -> TextSecondary
        level <= 25 -> NeonMint
        level <= 50 -> NeonCyan
        level <= 75 -> NeonViolet
        else -> NeonPink
    }

    NeonCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("STRESS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonMint)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = level?.toString() ?: "--",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = stressColor,
                    )
                    Text(
                        text = "  ${Formatters.stressCategory(level)}",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("Avg", st.average?.toString() ?: "--", NeonCyan)
                MiniStat("Max", st.max?.toString() ?: "--", NeonPink)
            }
        }

        val rest = (st.restMinutes ?: 0).coerceAtLeast(0)
        val low = (st.lowMinutes ?: 0).coerceAtLeast(0)
        val med = (st.mediumMinutes ?: 0).coerceAtLeast(0)
        val high = (st.highMinutes ?: 0).coerceAtLeast(0)
        if (rest + low + med + high > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1F1A38)),
            ) {
                if (rest > 0) Box(Modifier.weight(rest.toFloat()).height(8.dp).background(NeonMint))
                if (low > 0) Box(Modifier.weight(low.toFloat()).height(8.dp).background(NeonCyan))
                if (med > 0) Box(Modifier.weight(med.toFloat()).height(8.dp).background(NeonViolet))
                if (high > 0) Box(Modifier.weight(high.toFloat()).height(8.dp).background(NeonPink))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StageChip("Rest", Formatters.durationHoursMinutes(rest * 60), "", NeonMint, Modifier.weight(1f))
                StageChip("Low", Formatters.durationHoursMinutes(low * 60), "", NeonCyan, Modifier.weight(1f))
                StageChip("Med", Formatters.durationHoursMinutes(med * 60), "", NeonViolet, Modifier.weight(1f))
                StageChip("High", Formatters.durationHoursMinutes(high * 60), "", NeonPink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActivityAndHrvCard(snapshot: GarminSnapshot) {
    val act = snapshot.activity
    val hrv = snapshot.hrv
    val numFmt = NumberFormat.getIntegerInstance()

    NeonCard {
        Text("ACTIVITY & RECOVERY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonCyan)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatBox(
                label = "STEPS",
                value = act.steps?.let { numFmt.format(it) } ?: "--",
                sub = act.stepGoal?.let { "Goal ${numFmt.format(it)}" } ?: "Today",
                color = NeonBlue,
                modifier = Modifier.weight(1f),
            )
            StatBox(
                label = "HRV",
                value = hrv.lastNightAvg?.let { "$it ms" } ?: "--",
                sub = buildString {
                    append(Formatters.hrvStatusLabel(hrv.status))
                    hrv.weeklyAvg?.let { append(" • 7d $it") }
                },
                color = NeonViolet,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatBox(
                label = "CALORIES",
                value = act.activeCalories?.let { "${numFmt.format(it)} act" } ?: "--",
                sub = act.totalCalories?.let { "${numFmt.format(it)} total kcal" } ?: "kcal",
                color = NeonPinkSoft,
                modifier = Modifier.weight(1f),
            )
            StatBox(
                label = "INTENSITY",
                value = act.intensityMinutes?.let { "$it min" } ?: "--",
                sub = "Active minutes",
                color = NeonCyan,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NeonCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardFill)
            .border(1.5.dp, NeonBorderBrush, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@Composable
private fun StageChip(
    label: String,
    value: String,
    pct: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(TileFill)
            .border(1.dp, SubtleTileBorderBrush, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)
        if (pct.isNotEmpty()) {
            Text(pct, fontSize = 10.sp, color = TextMuted)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TileFill)
            .border(1.dp, SubtleTileBorderBrush, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(TileFill)
            .border(1.dp, SubtleTileBorderBrush, RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        Text(sub, fontSize = 11.sp, color = TextSecondary, maxLines = 1)
    }
}

@Composable
private fun NeonLineChart(
    values: List<Int>,
    lineColor: Color,
    minOverride: Float?,
    maxOverride: Float?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minV = minOverride ?: (values.min().toFloat() - 5f)
        val maxV = maxOverride ?: (values.max().toFloat() + 5f)
        val range = (maxV - minV).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).toFloat()

        // Subtle horizontal guide lines
        for (i in 0..2) {
            val y = size.height * (i / 2f)
            drawLine(
                color = Color(0x22FFFFFF),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minV) / range).coerceIn(0f, 1f)
            val y = size.height - (norm * size.height)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
