package com.example.krakenhub

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class KrakenCompanionService : Service() {

    companion object {
        private const val CHANNEL_ID = "kraken_hub_channel"
        private const val NOTIFICATION_ID = 101

        // Shared state observed by the UI
        val isConnected = MutableStateFlow(false)
        val batteryLevel = MutableStateFlow(-1) // -1 means unknown
        val deviceName = MutableStateFlow("Triggr Kraken 4")
        lateinit var audioManager: KrakenAudioManager
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }

            val name = device?.name ?: return
            if (!name.contains("Kraken", ignoreCase = true)) return

            deviceName.value = name

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    isConnected.value = true
                    updateNotification("Connected • Battery: ${batteryLevel.value}%")
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    isConnected.value = false
                    batteryLevel.value = -1
                    updateNotification("Disconnected")
                }
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                    val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (level != -1) {
                        batteryLevel.value = level
                        isConnected.value = true
                        updateNotification("Connected • Battery: $level%")
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = KrakenAudioManager(this).apply { initAudioEffects() }
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Waiting for Kraken 4..."))

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        }
        registerReceiver(bluetoothReceiver, filter)
        checkAlreadyConnectedDevices()
    }

    @SuppressLint("MissingPermission")
    private fun checkAlreadyConnectedDevices() {
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter? = btManager.adapter
        adapter?.bondedDevices?.forEach { device ->
            if (device.name?.contains("Kraken", ignoreCase = true) == true) {
                // Uses reflection to read cached battery level if already connected
                try {
                    val method = device.javaClass.getMethod("getBatteryLevel")
                    val level = method.invoke(device) as Int
                    if (level in 0..100) {
                        isConnected.value = true
                        batteryLevel.value = level
                        deviceName.value = device.name
                        updateNotification("Connected • Battery: $level%")
                    }
                } catch (_: Exception) { }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Kraken 4 Companion Service",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Triggr Kraken 4")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        unregisterReceiver(bluetoothReceiver)
        audioManager.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
