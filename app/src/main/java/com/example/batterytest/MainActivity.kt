package com.example.batterytest

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.database.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.log10

val STATIONS = listOf("station_1", "station_2")
const val TEST_MS = 3_600_000L
typealias Node = Map<String, Any?>
fun Node?.num(k: String) = (this?.get(k) as? Number)?.toLong()

class Vm(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("cfg", 0)
    var threshold by mutableStateOf(prefs.getString("thr", "25") ?: "25")
    var host by mutableStateOf<String?>(null)
    var error by mutableStateOf("")
    var now by mutableStateOf(0L)
    val live = mutableStateMapOf<String, Node>()
    val battery = mutableStateMapOf<String, Node>()
    val test = mutableStateMapOf<String, Node>()
    val history = mutableStateMapOf<String, List<Pair<Float, Float>>>()
    private var db: FirebaseDatabase? = null
    private var offset = 0L
    private val lowSince = mutableMapOf<String, Long>()
    private var lastLive = 0L
    private val buds = EarbudBatteryManager(app)
    private val subs = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()

    init {
        connect()
        viewModelScope.launch {
            var tick = 0
            while (true) {
                now = System.currentTimeMillis() + offset
                host?.let { s ->
                    if (tick % 5 == 0) pushBattery(s)
                    val start = test[s].num("startTs")
                    if (test[s]?.get("running") == true && start != null && now - start >= TEST_MS) stop(s)
                }
                tick++
                delay(1000)
            }
        }
    }

    private fun listen(path: String, block: (Any?) -> Unit) {
        val ref = db!!.getReference(path)
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) = block(s.value)
            override fun onCancelled(e: DatabaseError) { error = e.message }
        }
        ref.addValueEventListener(l)
        subs.add(ref to l)
    }

    @Suppress("UNCHECKED_CAST")
    private fun connect() {
        val ctx = getApplication<Application>()
        if (FirebaseApp.getApps(ctx).isEmpty()) return
        runCatching {
            subs.forEach { it.first.removeEventListener(it.second) }; subs.clear()
            live.clear(); battery.clear(); test.clear(); history.clear(); host = null
            db = FirebaseDatabase.getInstance()
            listen(".info/serverTimeOffset") { offset = (it as? Number)?.toLong() ?: 0 }
            STATIONS.forEach { s ->
                listen("stations/$s/battery") { battery[s] = it as? Node ?: emptyMap() }
                listen("stations/$s/test") { test[s] = it as? Node ?: emptyMap() }
                listen("stations/$s/live") { v ->
                    val n = v as? Node ?: return@listen
                    live[s] = n
                    val l = (n["left_rms"] as? Number)?.toFloat() ?: 0f
                    val r = (n["right_rms"] as? Number)?.toFloat() ?: 0f
                    history[s] = (history[s].orEmpty() + (l to r)).takeLast(60)
                    if (s == host) detect(s, n, l, r)
                }
            }
            error = ""
        }.onFailure { error = "Connection failed: ${it.message}" }
    }

    fun online(s: String) = live[s].num("ts")?.let { now - it <= 3000 } == true
    fun ref(s: String, node: String) = db?.getReference("stations/$s/$node")

    private fun detect(s: String, n: Node, l: Float, r: Float) {
        val ts = n.num("ts") ?: return
        val t = test[s]
        val start = t.num("startTs")
        // a data gap means the ESP32 dropped out, not the earbud
        if (ts - lastLive > 3000 || System.currentTimeMillis() + offset - ts > 3000) lowSince.clear()
        lastLive = ts
        if (t?.get("running") != true || start == null) { lowSince.clear(); return }
        val limit = threshold.toFloatOrNull() ?: 25f
        listOf("L" to l, "R" to r).forEach { (side, rms) ->
            if (rms >= limit) lowSince.remove(side)
            else {
                val since = lowSince.getOrPut(side) { ts }
                if (ts - since >= 5000 && t["dead$side"] == null)
                    ref(s, "test")?.updateChildren(mapOf("dead$side" to since - start, "dead${side}At" to since))
            }
        }
    }

    private fun pushBattery(s: String) {
        val r = buds.read()
        ref(s, "battery")?.setValue(mapOf("name" to r.name, "left" to r.left, "right" to r.right,
            "overall" to r.overall, "source" to r.source, "ts" to ServerValue.TIMESTAMP))
    }

    fun updateThreshold(v: String) {
        threshold = v
        prefs.edit().putString("thr", v).apply()
    }
    fun toggleHost(s: String, on: Boolean) {
        lowSince.clear(); host = if (on) s else null
        prefs.edit().putString("thr", threshold).apply()
    }
    fun manual(s: String, key: String, v: String) {
        ref(s, "test/$key")?.setValue(v.filter(Char::isDigit).take(3).toIntOrNull()?.coerceAtMost(100))
    }
    fun start(s: String) {
        lowSince.clear()
        ref(s, "test")?.setValue(mapOf("running" to true, "startTs" to now,
            "startL" to (test[s].num("startL") ?: battery[s].num("left")),
            "startR" to (test[s].num("startR") ?: battery[s].num("right"))))
    }
    fun stop(s: String) {
        test[s] = test[s].orEmpty() + ("running" to false)
        ref(s, "test")?.updateChildren(mapOf("running" to false, "endTs" to now,
            "endL" to (test[s].num("endL") ?: battery[s].num("left")),
            "endR" to (test[s].num("endR") ?: battery[s].num("right"))))
    }
    fun report(s: String): String {
        val t = test[s]
        val start = t.num("startTs") ?: return "No test yet"
        val end = if (t?.get("running") == true) now else t.num("endTs") ?: now
        return "$s ${battery[s]?.get("name") ?: ""}\nElapsed ${formatClock(end - start)}\n" + listOf("L", "R").joinToString("\n") { side ->
            val a = t.num("start$side")
            val b = t.num("end$side") ?: battery[s].num(if (side == "L") "left" else "right")
            val drain = if (a != null && b != null) "start $a%, now/end $b%, drain ${a - b}%" else "battery level not available"
            val dead = t.num("dead$side")?.let { "Audio Stopped / Dead at ${formatClock(it)} (${java.util.Date(t.num("dead${side}At") ?: 0)})" } ?: "no dropout"
            "$side: $drain; $dead"
        }
    }
    override fun onCleared() {
        subs.forEach { it.first.removeEventListener(it.second) }
        subs.clear()
        buds.close()
    }
}

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()
    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    override fun onCreate(state: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 31) ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            BatteryTestTheme {
                Screen(vm)
            }
        }
    }
}

@Composable
fun Screen(vm: Vm) {
    var tab by remember { mutableStateOf(0) }
    var selectedStation by remember { mutableStateOf(0) }

    val title = when (tab) {
        0 -> "Battery Test"
        1 -> "Stations"
        else -> "Calibration"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AppColors.Background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.BarSurface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = { tab = 2 }) {
                        Icon(
                            imageVector = AppIcons.Settings,
                            contentDescription = "Calibration",
                            tint = if (tab == 2) AppColors.AccentCyan else AppColors.TextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = AppColors.BarDivider)
            }
        },
        bottomBar = {
            TelemetryBottomBar(
                selectedTab = tab,
                onSelect = { tab = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (vm.error.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.OfflineBg)
                        .border(1.dp, AppColors.OfflineBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(AppColors.OfflineText))
                    Text(vm.error, color = AppColors.OfflineText, fontSize = 13.sp)
                }
            }

            when (tab) {
                0 -> DashboardContent(
                    vm = vm,
                    onOpenStation = { idx ->
                        selectedStation = idx
                        tab = 1
                    }
                )
                1 -> StationControlContent(
                    vm = vm,
                    selectedIndex = selectedStation,
                    onSelectStation = { selectedStation = it }
                )
                else -> CalibrationContent(vm = vm)
            }
        }
    }
}

@Composable
private fun DashboardContent(
    vm: Vm,
    onOpenStation: (Int) -> Unit
) {
    STATIONS.forEachIndexed { idx, s ->
        DashboardStationCard(
            vm = vm,
            station = s,
            onClick = { onOpenStation(idx) }
        )
    }

    // Subtle footer matching "Live Firebase Realtime Telemetry"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val anyOnline = STATIONS.any { vm.online(it) }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (anyOnline) AppColors.AccentCyan else AppColors.TextMuted)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Live Firebase Realtime Telemetry",
            color = AppColors.TextSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun StationControlContent(
    vm: Vm,
    selectedIndex: Int,
    onSelectStation: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val s = STATIONS[selectedIndex]
    val h = vm.history[s].orEmpty()
    val b = vm.battery[s]
    val t = vm.test[s]
    val isHost = vm.host == s
    val online = vm.online(s)
    val peak = h.maxOfOrNull { maxOf(it.first, it.second) } ?: 0f
    val thr = vm.threshold.toFloatOrNull() ?: 25f
    val peakDbfs = if (peak > 0f) "%.1f dBFS".format(20 * log10(peak / 2048f)) else "--"
    val last = h.lastOrNull()

    // Segmented station selector pill
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppColors.BarSurface)
            .border(1.dp, AppColors.CardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        STATIONS.forEachIndexed { idx, st ->
            val selected = idx == selectedIndex
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) AppColors.AccentCyanSoft else Color.Transparent)
                    .clickable { onSelectStation(idx) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (vm.online(st)) AppColors.OnlineText else AppColors.OfflineText)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stationTitle(st),
                    color = if (selected) AppColors.AccentCyan else AppColors.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }

    // Host Bridge toggle card
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isHost) "Host Bridge" else "Remote Viewer",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StatusBadge(online = online)
                }
                Text(
                    text = if (isHost) "Keep app open for dropout detection & auto-stop"
                    else "Enable to control tests and push earbud battery",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = isHost,
                onCheckedChange = { vm.toggleHost(s, it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AppColors.AccentCyan,
                    uncheckedThumbColor = AppColors.TextSecondary,
                    uncheckedTrackColor = AppColors.TrackBg,
                    uncheckedBorderColor = AppColors.CardBorder
                )
            )
        }
    }

    // Live Audio Waveform Card
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Live Audio Monitor", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Peak $peakDbfs",
                color = AppColors.TextSecondary,
                fontSize = 12.sp
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.PillSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LEFT", color = AppColors.AccentLeft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = last?.let { "%.1f".format(it.first) } ?: "--",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.PillSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RIGHT", color = AppColors.AccentRight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = last?.let { "%.1f".format(it.second) } ?: "--",
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        WaveformMonitor(history = h, threshold = thr, height = 180.dp)
    }

    // Earbud Battery Card with dual L/R glass cylinders
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Headphones,
                    contentDescription = null,
                    tint = AppColors.AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = (b?.get("name") as? String)?.takeIf { it.isNotBlank() } ?: "Earbud Battery",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = (b?.get("source") as? String) ?: "No host data",
                color = AppColors.TextMuted,
                fontSize = 11.sp
            )
        }

        val leftPct = b.num("left")?.toInt()
        val rightPct = b.num("right")?.toInt()
        val overallPct = b.num("overall")?.toInt()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.ChamberBg)
                .border(1.dp, AppColors.ChamberBorder, RoundedCornerShape(14.dp))
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassCylinderGauge(
                    percent = leftPct,
                    accentOverride = AppColors.AccentLeft,
                    modifier = Modifier.width(82.dp).height(96.dp)
                )
                Text("Left", color = AppColors.AccentLeft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = leftPct?.let { "$it%" } ?: "N/A",
                    color = AppColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassCylinderGauge(
                    percent = rightPct,
                    accentOverride = AppColors.AccentRight,
                    modifier = Modifier.width(82.dp).height(96.dp)
                )
                Text("Right", color = AppColors.AccentRight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = rightPct?.let { "$it%" } ?: "N/A",
                    color = AppColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = AppIcons.BatteryBolt,
                    contentDescription = null,
                    tint = if (overallPct != null) AppColors.OnlineText else AppColors.TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                Text("Overall", color = AppColors.TextSecondary, fontSize = 12.sp)
                Text(
                    text = overallPct?.let { "$it%" } ?: "--%",
                    color = AppColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }
    }

    // 1-Hour Battery Test Card
    SectionCard {
        val running = t?.get("running") == true
        val startTs = t.num("startTs")
        val endTs = if (running) vm.now else t.num("endTs") ?: vm.now
        val elapsedMs = if (startTs != null && endTs >= startTs) endTs - startTs else 0L

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("1-Hour Test", style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (startTs != null) "${formatClock(elapsedMs)} / 60:00" else "Idle",
                color = if (running) AppColors.OnlineText else AppColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        TelemetryProgressBar(
            progress = if (startTs != null) (elapsedMs.toFloat() / TEST_MS.toFloat()).coerceIn(0f, 1f) else 0f,
            color = if (running) AppColors.OnlineText else AppColors.AccentCyan
        )

        listOf(
            listOf("startL" to "Start L%", "startR" to "Start R%"),
            listOf("endL" to "Now/End L%", "endR" to "Now/End R%")
        ).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (k, label) ->
                    OutlinedTextField(
                        value = t.num(k)?.toString() ?: "",
                        onValueChange = { vm.manual(s, k, it) },
                        modifier = Modifier.weight(1f),
                        enabled = isHost,
                        label = { Text(label) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = darkFieldColors()
                    )
                }
            }
        }

        Button(
            onClick = { if (running) vm.stop(s) else vm.start(s) },
            enabled = isHost,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) AppColors.OfflineText else AppColors.AccentCyan,
                contentColor = if (running) Color.White else Color(0xFF001829),
                disabledContainerColor = AppColors.TrackBg,
                disabledContentColor = AppColors.TextMuted
            )
        ) {
            Text(
                text = if (running) "Stop Test" else "Start 1-Hour Test",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        // Report box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.ChamberBg)
                .border(1.dp, AppColors.ChamberBorder, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Text(
                text = vm.report(s),
                color = AppColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }

        OutlinedButton(
            onClick = {
                ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, vm.report(s)),
                        "Share report"
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AppColors.CardBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.AccentCyan)
        ) {
            Icon(AppIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Share Report", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CalibrationContent(vm: Vm) {
    val ctx = LocalContext.current
    val notifEnabled = remember(ctx) {
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    }

    // Noise-floor threshold card
    SectionCard {
        Text("Noise-Floor Threshold", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "Audio RMS below this level for 5 seconds marks the earbud as stopped/dead during a test.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        OutlinedTextField(
            value = vm.threshold,
            onValueChange = { vm.updateThreshold(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Threshold (RMS)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = darkFieldColors()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("15", "25", "40", "60").forEach { preset ->
                val selected = vm.threshold == preset
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) AppColors.AccentCyanSoft else AppColors.PillSurface)
                        .border(
                            1.dp,
                            if (selected) AppColors.AccentCyan else AppColors.CardBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { vm.updateThreshold(preset) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset,
                        color = if (selected) AppColors.AccentCyan else AppColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // Host permissions card
    SectionCard {
        Text("Host Bridge Setup", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.PillSurface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Notification Access", color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = if (notifEnabled) "Granted — reading per-bud notifications" else "Required for Realme/HeyTap battery %",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            MiniTag(
                text = if (notifEnabled) "ACTIVE" else "OFF",
                color = if (notifEnabled) AppColors.OnlineText else AppColors.AccentAmber
            )
        }
        Button(
            onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.AccentCyanSoft,
                contentColor = AppColors.AccentCyan
            )
        ) {
            Text("Allow Notification Access", fontWeight = FontWeight.SemiBold)
        }
    }

    // Telemetry diagnostics card
    SectionCard {
        Text("Telemetry Status", style = MaterialTheme.typography.titleMedium)
        STATIONS.forEach { s ->
            val online = vm.online(s)
            val liveTs = vm.live[s].num("ts")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.PillSurface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stationTitle(s), color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (online) "Streaming live" else "Last seen: ${formatAge(vm.now, liveTs)}",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                StatusBadge(online = online)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Screen Wake Lock", color = AppColors.TextSecondary, fontSize = 13.sp)
            Text("Keep Screen On", color = AppColors.OnlineText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
