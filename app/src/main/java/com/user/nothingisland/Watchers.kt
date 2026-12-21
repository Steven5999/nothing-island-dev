package com.user.nothingisland

import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources
import android.database.ContentObserver
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Écoute les événements système et les envoie dans le IslandBus. */
class Watchers(private val ctx: Context) {
    private val h = Handler(Looper.getMainLooper())
    private val t0 = SystemClock.elapsedRealtime()
    private val undo = mutableListOf<() -> Unit>()
    private var lastLevel = -1
    private var lastPlugged: Boolean? = null
    private var lastDark = isDark()
    private var lastUsb: Boolean? = null
    private var torchLevel = 0

    private fun isDark() =
        (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** Ignore les callbacks "état initial" des 3 premières secondes. */
    private fun emit(e: IslandEvent, d: String? = null) {
        if (SystemClock.elapsedRealtime() - t0 > 3000) IslandBus.emit(Signal.Event(e, d))
    }

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_USER_PRESENT -> emit(IslandEvent.DEVICE_UNLOCKED)
                Intent.ACTION_AIRPLANE_MODE_CHANGED ->
                    emit(if (i.getBooleanExtra("state", false)) IslandEvent.AIRPLANE_ON else IslandEvent.AIRPLANE_OFF)
                "android.net.wifi.WIFI_AP_STATE_CHANGED" -> when (i.getIntExtra("wifi_state", 0)) {
                    13 -> emit(IslandEvent.HOTSPOT_ON)
                    11 -> emit(IslandEvent.HOTSPOT_OFF)
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val f = c.getSystemService(NotificationManager::class.java).currentInterruptionFilter
                    emit(if (f == NotificationManager.INTERRUPTION_FILTER_ALL) IslandEvent.DND_OFF else IslandEvent.DND_ON)
                }
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    val d = isDark()
                    if (d != lastDark) { lastDark = d; emit(if (d) IslandEvent.DARK_ON else IslandEvent.DARK_OFF) }
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val m = c.getSystemService(AudioManager::class.java).ringerMode
                    emit(IslandEvent.SOUND_PROFILE, when (m) {
                        AudioManager.RINGER_MODE_SILENT -> "SILENCIEUX"
                        AudioManager.RINGER_MODE_VIBRATE -> "VIBREUR"
                        else -> "SONNERIE"
                    })
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> emit(IslandEvent.USB_ON)
                UsbManager.ACTION_USB_DEVICE_DETACHED -> emit(IslandEvent.USB_OFF)
                "android.hardware.usb.action.USB_STATE" -> {
                    val on = i.getBooleanExtra("connected", false)
                    if (lastUsb != null && lastUsb != on) emit(if (on) IslandEvent.USB_ON else IslandEvent.USB_OFF)
                    lastUsb = on
                }
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val name = runCatching {
                        i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.name
                    }.getOrNull()?.uppercase()
                    emit(if (i.action == BluetoothDevice.ACTION_ACL_CONNECTED) IslandEvent.BT_ON else IslandEvent.BT_OFF, name)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    if (lastLevel != -1 && !plugged) {
                        listOf(20, 10, 5).forEach { t -> if (lastLevel > t && lvl <= t) emit(IslandEvent.LOW_BATTERY, "$lvl %") }
                    }
                    if (lastPlugged != null && lastPlugged != plugged && plugged) {
                        run {
                            val volts = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f
                            val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                            val ua = runCatching { c.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrDefault(0)
                            val watts = Math.abs(ua / 1_000_000f * volts)
                            val stats = mutableListOf<String>()
                            if (volts > 0f) stats += String.format("%.1f V", volts)
                            if (watts > 0.05f) stats += String.format("%.1f W", watts)
                            if (temp > 0f) stats += String.format("%.1f °C", temp)
                            IslandBus.emit(Signal.Live(LiveItem(Integration.CHARGING, "$lvl %", "EN CHARGE", ttlMs = 7000,
                                card = CardData("$lvl %", "EN CHARGE", runCatching { c.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining() }.getOrDefault(-1L).takeIf { it > 0 }?.let { "${it / 60000} MIN RESTANTES" }, GlyphView.BOLT, compact = "$lvl %", stats = stats, fill = lvl / 100f, autoOpen = true))))
                        }
                    }
                    // Alerte de charge : à 80 % ou 100 % (réglage « Alerte de charge »), animation + vibration
                    val alertAt = when (Prefs.int(ctx, "charge_alert", 0)) { 1 -> 80; 2 -> 100; else -> 0 }
                    if (alertAt > 0 && plugged && lastLevel != -1 && lastLevel < alertAt && lvl >= alertAt &&
                        SystemClock.elapsedRealtime() - t0 > 3000) {
                        val done = alertAt == 100
                        val sub = if (done) "CHARGE TERMINÉE" else "CHARGE À $alertAt %"
                        IslandBus.emit(Signal.Live(LiveItem(Integration.CHARGING, "$lvl %", sub, ttlMs = 5000,
                            card = CardData("$lvl %", sub, null, GlyphView.BOLT, compact = "$lvl %", fill = lvl / 100f))))
                        Haptics.chargeAlert(ctx)
                    }
                    lastPlugged = plugged
                    lastLevel = lvl
                }
            }
        }
    }

    fun start() {
        val f = IntentFilter().apply {
            listOf(
                Intent.ACTION_USER_PRESENT, Intent.ACTION_AIRPLANE_MODE_CHANGED, "android.net.wifi.WIFI_AP_STATE_CHANGED",
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED, Intent.ACTION_CONFIGURATION_CHANGED,
                AudioManager.RINGER_MODE_CHANGED_ACTION, UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED, "android.hardware.usb.action.USB_STATE",
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED, Intent.ACTION_BATTERY_CHANGED,
            ).forEach { addAction(it) }
        }
        ContextCompat.registerReceiver(ctx, rx, f, ContextCompat.RECEIVER_EXPORTED)
        undo += { runCatching { ctx.unregisterReceiver(rx) } }

        // Wi-Fi + VPN
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        fun netCb(on: IslandEvent, off: IslandEvent) = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { emit(on) }
            override fun onLost(network: Network) { emit(off) }
        }
        val wifi = netCb(IslandEvent.WIFI_ON, IslandEvent.WIFI_OFF)
        cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), wifi)
        undo += { runCatching { cm.unregisterNetworkCallback(wifi) } }
        val vpn = netCb(IslandEvent.VPN_ON, IslandEvent.VPN_OFF)
        cm.registerNetworkCallback(
            NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN).build(), vpn)
        undo += { runCatching { cm.unregisterNetworkCallback(vpn) } }

        // Casque filaire / Bluetooth audio
        val am = ctx.getSystemService(AudioManager::class.java)
        val hpTypes = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLE_HEADSET)
        val adc = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(l: Array<out AudioDeviceInfo>) {
                l.firstOrNull { it.isSink && it.type in hpTypes }?.let { emit(IslandEvent.HEADPHONES_ON, it.productName?.toString()?.uppercase()) }
            }
            override fun onAudioDevicesRemoved(l: Array<out AudioDeviceInfo>) {
                l.firstOrNull { it.isSink && it.type in hpTypes }?.let { emit(IslandEvent.HEADPHONES_OFF, it.productName?.toString()?.uppercase()) }
            }
        }
        am.registerAudioDeviceCallback(adc, h)
        undo += { runCatching { am.unregisterAudioDeviceCallback(adc) } }

        // Luminosité adaptative + rotation auto
        val res = ctx.contentResolver
        fun observe(key: String, read: () -> Boolean, on: IslandEvent, off: IslandEvent) {
            var last = read()
            val o = object : ContentObserver(h) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    val now = read()
                    if (now != last) { last = now; emit(if (now) on else off) }
                }
            }
            res.registerContentObserver(Settings.System.getUriFor(key), false, o)
            undo += { res.unregisterContentObserver(o) }
        }
        observe(Settings.System.SCREEN_BRIGHTNESS_MODE,
            { Settings.System.getInt(res, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == 1 },
            IslandEvent.ADAPTIVE_ON, IslandEvent.ADAPTIVE_OFF)
        observe(Settings.System.ACCELEROMETER_ROTATION,
            { Settings.System.getInt(res, Settings.System.ACCELEROMETER_ROTATION, 0) == 1 },
            IslandEvent.ROTATE_ON, IslandEvent.ROTATE_OFF)

        // Lampe torche (intégration)
        val cam = ctx.getSystemService(CameraManager::class.java)
        val tcb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (enabled) IslandBus.emit(Signal.Live(torchItem(cam, cameraId)))
                else IslandBus.emit(Signal.Clear(Integration.FLASHLIGHT))
            }
        }
        cam.registerTorchCallback(tcb, h)
        undo += { runCatching { cam.unregisterTorchCallback(tcb) } }
    }

    private fun torchItem(cam: CameraManager, id: String): LiveItem {
        val acts = mutableListOf(LiveAction("ÉTEINDRE") { runCatching { cam.setTorchMode(id, false) } })
        var maxLvl = 1
        var curLvl = 1
        if (Build.VERSION.SDK_INT >= 33) {
            maxLvl = cam.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
            curLvl = runCatching { cam.getTorchStrengthLevel(id) }.getOrDefault(maxLvl)
            if (maxLvl > 1) acts += LiveAction("LUMINOSITÉ") {
                torchLevel = (torchLevel % 4) + 1
                runCatching { cam.turnOnTorchWithStrengthLevel(id, maxOf(1, maxLvl * torchLevel / 4)) }
            }
        }
        val max = maxLvl
        val card = CardData(
            "LAMPE TORCHE", if (max > 1) "${curLvl * 100 / max} % INTENSITÉ" else "ALLUMÉE", null, GlyphView.POWER,
            compact = "ON",
            level = if (max > 1) curLvl / max.toFloat() else -1f,
            levelSuffix = if (max > 1) "INTENSITÉ" else null,
            onLevel = { f -> if (Build.VERSION.SDK_INT >= 33) runCatching { cam.turnOnTorchWithStrengthLevel(id, (f * max).toInt().coerceIn(1, max)) } },
            action = { runCatching { cam.setTorchMode(id, false) } },
        )
        return LiveItem(Integration.FLASHLIGHT, "LAMPE TORCHE", "ALLUMÉE", actions = acts, card = card)
    }

    fun stop() { undo.forEach { runCatching { it() } }; undo.clear() }
}
