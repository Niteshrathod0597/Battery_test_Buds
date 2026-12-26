package com.example.batterytest

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.*
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import java.util.UUID

data class Reading(val name: String?, val left: Int?, val right: Int?, val overall: Int?, val source: String)

class RealmeBatteryNotificationListener : NotificationListenerService() {
    companion object {
        @Volatile var left: Int? = null
        @Volatile var right: Int? = null
        @Volatile var at = 0L
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val p = sbn.packageName.lowercase()
        if (listOf("realme", "heytap", "oplus", "melody", "bluetooth").none { it in p }) return
        val e = sbn.notification.extras
        val text = listOf("android.title", "android.text", "android.bigText").joinToString(" ") { e.getCharSequence(it)?.toString() ?: "" }
        fun find(side: String) = Regex("\\b(?:$side)\\b\\s*[:\\-]?\\s*(\\d{1,3})\\s*%", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.toInt()?.takeIf { it <= 100 }
        val l = find("L|Left"); val r = find("R|Right")
        if (l != null || r != null) { left = l; right = r; at = System.currentTimeMillis() }
    }
}

@SuppressLint("MissingPermission")
class EarbudBatteryManager(private val ctx: Context) {
    private val adapter = ctx.getSystemService(BluetoothManager::class.java).adapter
    private var a2dp: BluetoothProfile? = null
    private var gatt: BluetoothGatt? = null
    private var gattLevels = listOf<Int>()
    private var lastGatt = 0L
    private var broadcastLevel: Int? = null
    private var address: String? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            @Suppress("DEPRECATION")
            val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            if (d?.address == address)
                broadcastLevel = i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1).takeIf { it in 0..100 }
        }
    }

    init {
        ContextCompat.registerReceiver(ctx, receiver,
            IntentFilter("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"), ContextCompat.RECEIVER_EXPORTED)
    }

    private fun connect() {
        if (a2dp != null) return
        runCatching {
            adapter?.getProfileProxy(ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(p: Int, proxy: BluetoothProfile) { a2dp = proxy }
                override fun onServiceDisconnected(p: Int) { a2dp = null }
            }, BluetoothProfile.A2DP)
        }
    }

    private fun readGatt(d: BluetoothDevice) {
        gatt?.close()
        val found = mutableListOf<Int>()
        val queue = ArrayDeque<BluetoothGattCharacteristic>()
        gatt = d.connectGatt(ctx, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
                if (state == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
            }
            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val svc = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
                val chr = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
                g.services.filter { it.uuid == svc }.forEach { s -> queue.addAll(s.characteristics.filter { it.uuid == chr }) }
                queue.removeFirstOrNull()?.let { g.readCharacteristic(it) }
            }
            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
            override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) c.value?.firstOrNull()?.let { found.add(it.toInt()) }
                val next = queue.removeFirstOrNull()
                if (next != null) g.readCharacteristic(next) else gattLevels = found.toList()
            }
        })
    }

    fun read(): Reading {
        connect()
        return runCatching {
            val d = a2dp?.connectedDevices?.firstOrNull()
            if (d?.address != address) {
                address = d?.address; gattLevels = emptyList(); broadcastLevel = null; lastGatt = 0
                RealmeBatteryNotificationListener.at = 0
                gatt?.close(); gatt = null
            }
            if (d == null) return Reading(null, null, null, null, "No earbuds connected")
            val now = System.currentTimeMillis()
            if (now - lastGatt > 60_000) { lastGatt = now; gattLevels = emptyList(); readGatt(d) }
            val system = runCatching { d.javaClass.getMethod("getBatteryLevel").invoke(d) as Int }.getOrNull()
                ?.takeIf { it in 0..100 } ?: broadcastLevel
            val n = RealmeBatteryNotificationListener
            when {
                now - n.at < 600_000 -> Reading(d.name, n.left, n.right, system, "Notification")
                gattLevels.size >= 2 -> Reading(d.name, gattLevels[0], gattLevels[1], system, "GATT (L/R order assumed)")
                else -> Reading(d.name, null, null, system ?: gattLevels.firstOrNull(), "Per-bud level not available")
            }
        }.getOrElse { Reading(null, null, null, null, "Bluetooth permission missing or read failed") }
    }

    fun close() { gatt?.close(); runCatching { ctx.unregisterReceiver(receiver) } }
}
