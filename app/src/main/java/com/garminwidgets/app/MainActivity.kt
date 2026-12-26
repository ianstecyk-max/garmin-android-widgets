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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.garminwidgets.app.data.GarminPersonalApiClient
import com.garminwidgets.app.data.GarminSnapshot
import com.garminwidgets.app.data.SecureStore
import com.garminwidgets.app.sync.GarminSyncWorker
import com.garminwidgets.app.sync.SyncScheduler
import com.garminwidgets.app.ui.DashboardScreen
import com.garminwidgets.app.widget.DashboardWidgetReceiver
import com.garminwidgets.app.widget.SleepWidgetReceiver
import com.garminwidgets.app.widget.VitalsWidgetReceiver
import kotlinx.coroutines.launch
import java.time.LocalDate

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    secondary = Color(0xFFFF2A85),
    background = Color(0xFF080614),
    surface = Color(0xFF110D24),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SecureStore(this)
        setContent {
            MaterialTheme(colorScheme = AppDarkColors) {
                GarminWidgetsAppRoot(store = store)
            }
        }
    }
}

@Composable
private fun GarminWidgetsAppRoot(store: SecureStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialSnapshot = remember { store.getSnapshot() }
    val initialHasData = store.hasApiKey() || (initialSnapshot?.hasAnyMetric == true)

    var activeTab by remember { mutableIntStateOf(if (initialHasData) 0 else 1) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var apiKeyInput by remember { mutableStateOf(store.getApiKey().orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf(initialSnapshot) }
    var syncInterval by remember { mutableLongStateOf(store.getSyncIntervalMinutes()) }
    var isSyncing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun syncDate(date: LocalDate) {
        if (!store.hasApiKey()) {
            statusMessage = "Paste and save your Garmin Personal API key in Setup first."
            return
        }
        scope.launch {
            isSyncing = true
            statusMessage = null
            try {
                val isToday = date == LocalDate.now()
                val latest = GarminPersonalApiClient(store).fetchLatestSnapshot(
                    date = date,
                    persistToStore = isToday,
                )
                snapshot = latest
                if (isToday) {
                    GarminSyncWorker.updateAllWidgets(context)
                }
                statusMessage = latest.lastError
            } catch (e: Exception) {
                statusMessage = e.message ?: "Sync failed."
            } finally {
                isSyncing = false
            }
        }
    }

    fun loadDemoData() {
        scope.launch {
            val demo = GarminSnapshot.demo(LocalDate.now().toString())
            store.saveSnapshot(demo)
            snapshot = demo
            selectedDate = LocalDate.now()
            GarminSyncWorker.updateAllWidgets(context)
            statusMessage = "Demo data loaded onto dashboard & widgets."
            activeTab = 0
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D091D)) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Rounded.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Widgets & Setup") },
                    label = { Text("Widgets & Setup") },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (activeTab == 0) {
                DashboardScreen(
                    snapshot = snapshot,
                    selectedDate = selectedDate,
                    isSyncing = isSyncing,
                    statusMessage = statusMessage,
                    hasApiKey = store.hasApiKey(),
                    onPreviousDay = {
                        selectedDate = selectedDate.minusDays(1)
                        syncDate(selectedDate)
                    },
                    onNextDay = {
                        if (selectedDate.isBefore(LocalDate.now())) {
                            selectedDate = selectedDate.plusDays(1)
                            syncDate(selectedDate)
                        }
                    },
                    onRefresh = { syncDate(selectedDate) },
                    onOpenSetup = { activeTab = 1 },
                    onLoadDemo = { loadDemoData() },
                )
            } else {
                SetupScreen(
                    store = store,
                    apiKeyInput = apiKeyInput,
                    onApiKeyChange = { apiKeyInput = it },
                    showKey = showKey,
                    onToggleShowKey = { showKey = !showKey },
                    syncInterval = syncInterval,
                    onSyncIntervalChange = { mins ->
                        syncInterval = mins
                        store.setSyncIntervalMinutes(mins)
                        if (store.hasApiKey()) {
                            SyncScheduler.schedulePeriodic(context, mins)
                        }
                        statusMessage = "Background sync set to every ${if (mins >= 60) "${mins / 60}h" else "${mins}m"}."
                    },
                    isSyncing = isSyncing,
                    statusMessage = statusMessage,
                    onSaveAndSync = {
                        store.saveApiKey(apiKeyInput)
                        if (store.hasApiKey()) {
                            SyncScheduler.schedulePeriodic(context, syncInterval)
                            selectedDate = LocalDate.now()
                            syncDate(selectedDate)
                            activeTab = 0
                        } else {
                            statusMessage = "API key cleared."
                        }
                    },
                    onLoadDemo = { loadDemoData() },
                )
            }
        }
    }
}

@Composable
private fun SetupScreen(
    store: SecureStore,
    apiKeyInput: String,
    onApiKeyChange: (String) -> Unit,
    showKey: Boolean,
    onToggleShowKey: () -> Unit,
    syncInterval: Long,
    onSyncIntervalChange: (Long) -> Unit,
    isSyncing: Boolean,
    statusMessage: String?,
    onSaveAndSync: () -> Unit,
    onLoadDemo: () -> Unit,
) {
    val context = LocalContext.current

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Widgets & Setup",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // 1. Pin Widgets Card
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

        // 2. Garmin Personal API Key Setup Card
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
                    color = Color(0xFFB8C4E0),
                )

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = onApiKeyChange,
                    label = { Text("Personal API Key") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = onToggleShowKey) {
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
                        onClick = onSaveAndSync,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp).width(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF080614),
                            )
                        } else {
                            Text("Save & Sync")
                        }
                    }

                    OutlinedButton(
                        onClick = onLoadDemo,
                        enabled = !isSyncing,
                    ) {
                        Text("Demo Data")
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        fontSize = 12.sp,
                        color = Color(0xFF00E5FF),
                    )
                }
            }
        }

        // 3. Background Sync & Samsung Battery Settings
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
                            onClick = { onSyncIntervalChange(mins) },
                            label = { Text(label) },
                        )
                    }
                }

                Text(
                    text = "Galaxy Z Flip Tip: Set this app's Battery setting to Unrestricted so One UI doesn't pause background widget refreshes.",
                    fontSize = 12.sp,
                    color = Color(0xFFB8C4E0),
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
