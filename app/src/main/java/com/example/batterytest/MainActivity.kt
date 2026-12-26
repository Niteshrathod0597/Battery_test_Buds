package com.example.batterytest

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.*
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
        fun clock(ms: Long) = "%02d:%02d".format(ms / 60000, ms / 1000 % 60)
        val start = t.num("startTs") ?: return "No test yet"
        val end = if (t?.get("running") == true) now else t.num("endTs") ?: now
        return "$s ${battery[s]?.get("name") ?: ""}\nElapsed ${clock(end - start)}\n" + listOf("L", "R").joinToString("\n") { side ->
            val a = t.num("start$side")
            val b = t.num("end$side") ?: battery[s].num(if (side == "L") "left" else "right")
            val drain = if (a != null && b != null) "start $a%, now/end $b%, drain ${a - b}%" else "battery level not available"
            val dead = t.num("dead$side")?.let { "Audio Stopped / Dead at ${clock(it)} (${java.util.Date(t.num("dead${side}At") ?: 0)})" } ?: "no dropout"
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
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 31) ask.launch(Manifest.permission.BLUETOOTH_CONNECT)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { Screen(vm) } } }
    }
}

@Composable
fun Screen(vm: Vm) {
    var tab by remember { mutableStateOf(0) }
    val ctx = LocalContext.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TabRow(tab) {
            listOf("Station 1", "Station 2", "Overview").forEachIndexed { i, t ->
                Tab(tab == i, { tab = i }, text = { Text(t) })
            }
        }
        if (vm.error.isNotEmpty()) Text(vm.error, color = Color.Red)
        if (tab == 2) STATIONS.forEach { StationCard(vm, it, false) }
        else {
            val s = STATIONS[tab]
            Row {
                Switch(vm.host == s, { vm.toggleHost(s, it) })
                Text(if (vm.host == s) "  Host Bridge (keep app open)" else "  Remote Viewer")
            }
            OutlinedTextField(vm.threshold, { vm.updateThreshold(it) }, label = { Text("Noise-floor threshold (RMS)") }, singleLine = true)
            TextButton({ ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Allow notification access") }
            StationCard(vm, s, true)
        }
    }
}

@Composable
fun StationCard(vm: Vm, s: String, full: Boolean) {
    val ctx = LocalContext.current
    val h = vm.history[s].orEmpty()
    val b = vm.battery[s]
    val t = vm.test[s]
    val isHost = vm.host == s
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$s: " + if (vm.online(s)) "ESP32 Online" else "ESP32 Offline", style = MaterialTheme.typography.titleMedium)
            val peak = h.maxOfOrNull { maxOf(it.first, it.second) } ?: 0f
            val thr = vm.threshold.toFloatOrNull() ?: 25f
            val top = maxOf(peak * 1.25f, thr * 1.5f, 30f)
            Text("L (blue) ${h.lastOrNull()?.let { "%.1f".format(it.first) } ?: "-"}   R (orange) ${h.lastOrNull()?.let { "%.1f".format(it.second) } ?: "-"}   " +
                "Peak ${if (peak > 0) "%.1f dBFS".format(20 * log10(peak / 2048f)) else "-"}   Scale 0–${top.toInt()}")
            Canvas(Modifier.fillMaxWidth().height(if (full) 180.dp else 90.dp).background(Color(0xFF111418))) {
                val thrY = (size.height * (1 - thr / top)).coerceIn(0f, size.height)
                drawLine(
                    color = Color(0xBBFF5252),
                    start = Offset(0f, thrY),
                    end = Offset(size.width, thrY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
                fun line(v: List<Float>, c: Color) {
                    val p = Path()
                    v.forEachIndexed { i, y ->
                        val x = size.width * (i + 60 - v.size) / 59f
                        val py = (size.height * (1 - y / top)).coerceIn(0f, size.height)
                        if (i == 0) p.moveTo(x, py) else p.lineTo(x, py)
                    }
                    drawPath(p, c, style = Stroke(2.dp.toPx()))
                }
                line(h.map { it.first }, Color(0xFF29C5F6))
                line(h.map { it.second }, Color(0xFFFF7F50))
            }
            Text("Earbuds: ${b?.get("name") ?: "-"} (${b?.get("source") ?: "no host data"})")
            fun level(k: String) = b.num(k)?.let { "$it%" } ?: "Not available for these buds"
            Text("Left: ${level("left")}\nRight: ${level("right")}\nOverall: ${b.num("overall")?.let { "$it%" } ?: "Not available"}")
            if (full) {
                listOf(listOf("startL" to "Start L%", "startR" to "Start R%"), listOf("endL" to "Now/End L%", "endR" to "Now/End R%")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (k, label) ->
                            OutlinedTextField(t.num(k)?.toString() ?: "", { vm.manual(s, k, it) }, Modifier.weight(1f),
                                enabled = isHost, label = { Text(label) }, singleLine = true)
                        }
                    }
                }
                val running = t?.get("running") == true
                Button({ if (running) vm.stop(s) else vm.start(s) }, enabled = isHost) { Text(if (running) "Stop test" else "Start 1-hour test") }
            }
            Text(vm.report(s))
            if (full) TextButton({
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, vm.report(s)), "Share report"))
            }) { Text("Share report") }
        }
    }
}
