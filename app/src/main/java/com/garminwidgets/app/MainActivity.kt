package com.garminwidgets.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.garminwidgets.app.data.Formatters
import com.garminwidgets.app.data.GarminPersonalApiClient
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SecureStore
import com.garminwidgets.app.sync.GarminSyncWorker
import com.garminwidgets.app.sync.SyncScheduler
import com.garminwidgets.app.widget.DashboardWidgetReceiver
import com.garminwidgets.app.widget.SleepWidgetReceiver
import com.garminwidgets.app.widget.VitalsWidgetReceiver
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF818CF8),
    background = Color(0xFF0B1220),
    surface = Color(0xFF111C2E),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SecureStore(this)
        setContent {
            MaterialTheme(colorScheme = AppDarkColors) {
                GarminWidgetsScreen(store = store)
            }
        }
    }
}

@Composable
private fun GarminWidgetsScreen(store: SecureStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apiKeyInput by remember { mutableStateOf(store.getApiKey().orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf(store.getSnapshot()) }
    var syncInterval by remember { mutableLongStateOf(store.getSyncIntervalMinutes()) }
    var isSyncing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun syncNow() {
        if (!store.hasApiKey()) {
            statusMessage = "Paste and save your Garmin Personal API key first."
            return
        }
        scope.launch {
            isSyncing = true
            statusMessage = "Syncing with Garmin Personal API..."
            try {
                val latest = GarminPersonalApiClient(store).fetchLatestSnapshot()
                snapshot = latest
                GarminSyncWorker.updateAllWidgets(context)
                statusMessage = latest.lastError ?: "Synced successfully!"
            } catch (e: Exception) {
                statusMessage = e.message ?: "Sync failed."
            } finally {
                isSyncing = false
            }
        }
    }

    fun pinWidget(receiverClass: Class<*>, label: String) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, receiverClass)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                context,
                "Long-press your home screen → Widgets → $label",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Garmin Widgets",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Free, on-device Android widgets powered by the official Garmin Connect Personal API.",
                fontSize = 13.sp,
                color = Color(0xFF94A3B8),
            )

            // 1. Live Preview Card
            SnapshotPreviewCard(snapshot = snapshot)

            // 2. Pin Widgets Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Add Widgets to Home Screen", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pinWidget(DashboardWidgetReceiver::class.java, "Garmin Daily Dashboard") },
                            modifier = Modifier.weight(1f),
                        ) { Text("Dashboard", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { pinWidget(SleepWidgetReceiver::class.java, "Garmin Sleep") },
                            modifier = Modifier.weight(1f),
                        ) { Text("Sleep", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { pinWidget(VitalsWidgetReceiver::class.java, "Garmin Vitals") },
                            modifier = Modifier.weight(1f),
                        ) { Text("Vitals", fontSize = 12.sp) }
                    }
                }
            }

            // 3. Garmin Personal API Key Setup Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Garmin Personal API Key", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        TextButton(
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(GarminPersonalApiClient.PERSONAL_API_SETTINGS_URL),
                                )
                                context.startActivity(intent)
                            },
                        ) {
                            Text("Get Key ↗", fontSize = 12.sp)
                        }
                    }

                    Text(
                        text = "Sign in to Garmin Connect Web → Settings → Personal API Key → Create Key (pick 1 year). Stored encrypted on your phone via Android Keystore.",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                    )

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Personal API Key") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Hide" else "Show", fontSize = 11.sp)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                store.saveApiKey(apiKeyInput)
                                if (store.hasApiKey()) {
                                    SyncScheduler.schedulePeriodic(context, syncInterval)
                                    syncNow()
                                } else {
                                    statusMessage = "API key cleared."
                                }
                            },
                            enabled = !isSyncing,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.height(16.dp).width(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF0B1220),
                                )
                            } else {
                                Text("Save & Sync")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val demo = GarminSnapshot.demo(LocalDate.now().toString())
                                    store.saveSnapshot(demo)
                                    snapshot = demo
                                    GarminSyncWorker.updateAllWidgets(context)
                                    statusMessage = "Demo data loaded onto all widgets."
                                }
                            },
                            enabled = !isSyncing,
                        ) {
                            Text("Demo Data")
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage!!,
                            fontSize = 12.sp,
                            color = Color(0xFF38BDF8),
                        )
                    }
                }
            }

            // 4. Background Sync & Samsung Battery Settings
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Background Refresh Interval", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15L to "15m", 30L to "30m", 60L to "1h", 120L to "2h").forEach { (mins, label) ->
                            FilterChip(
                                selected = syncInterval == mins,
                                onClick = {
                                    syncInterval = mins
                                    store.setSyncIntervalMinutes(mins)
                                    if (store.hasApiKey()) {
                                        SyncScheduler.schedulePeriodic(context, mins)
                                    }
                                    statusMessage = "Background sync set to every $label."
                                },
                                label = { Text(label) },
                            )
                        }
                    }

                    Text(
                        text = "Galaxy Z Flip Tip: Set this app's Battery setting to Unrestricted so One UI doesn't pause background widget refreshes.",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(),
                    ) {
                        Text("Open App Battery Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotPreviewCard(snapshot: GarminSnapshot?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1726)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("LIVE WIDGET PREVIEW", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                val stamp = when {
                    snapshot == null -> "Not synced"
                    snapshot.isDemo -> "DEMO MODE"
                    snapshot.syncedAtEpochMs > 0L ->
                        "Synced ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(snapshot.syncedAtEpochMs))}"
                    else -> ""
                }
                Text(stamp, fontSize = 11.sp, color = Color(0xFF64748B))
            }

            if (snapshot == null || !snapshot.hasAnyMetric) {
                Text(
                    text = "No metrics yet. Tap \"Demo Data\" below to preview widgets right away, or paste your Garmin Personal API key.",
                    fontSize = 13.sp,
                    color = Color(0xFF94A3B8),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("SLEEP", fontSize = 10.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Bold)
                        Text(
                            text = Formatters.durationHoursMinutes(snapshot.sleep.totalSleepSeconds),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    snapshot.sleep.sleepScore?.let { score ->
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF1E3A5F), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Score $score • ${Formatters.sleepQualityLabel(score, snapshot.sleep.sleepQuality)}",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PreviewTile(
                        label = "BODY BAT",
                        value = snapshot.bodyBattery.current?.toString() ?: "--",
                        sub = if (snapshot.bodyBattery.charged != null && snapshot.bodyBattery.drained != null)
                            "+${snapshot.bodyBattery.charged} / -${snapshot.bodyBattery.drained}" else "Energy",
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f),
                    )
                    PreviewTile(
                        label = "STRESS",
                        value = snapshot.stress.displayLevel?.toString() ?: "--",
                        sub = Formatters.stressCategory(snapshot.stress.displayLevel),
                        accent = Color(0xFF34D399),
                        modifier = Modifier.weight(1f),
                    )
                    PreviewTile(
                        label = "HEART",
                        value = snapshot.heartRate.resting?.toString() ?: snapshot.heartRate.current?.toString() ?: "--",
                        sub = snapshot.heartRate.current?.let { "RHR • Now $it" } ?: "RHR bpm",
                        accent = Color(0xFFFB7185),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color(0xFF172338), RoundedCornerShape(12.dp))
            .padding(10.dp),
    ) {
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accent)
        Text(sub, fontSize = 10.sp, color = Color(0xFF94A3B8), maxLines = 1)
    }
}
