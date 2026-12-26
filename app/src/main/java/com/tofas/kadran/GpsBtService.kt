package com.tofas.kadran

import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class GpsBtService : Service(), LocationListener {

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_RESET_TRIP = "ACTION_RESET_TRIP"
        const val TARGET_DEVICE_NAME = "TOFAS_KADRAN"
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private var btSocket: BluetoothSocket? = null
    private var outStream: OutputStream? = null
    private var locationManager: LocationManager? = null
    private var isRunning = false
    @Volatile private var currentSpeedKmh = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESET_TRIP -> {
                sendRawData("RESET\n")
                return START_STICKY
            }
        }

        if (!isRunning) {
            isRunning = true
            startForegroundServiceNotification()
            startGpsUpdates()
            startBluetoothLoop()
        }
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "tofas_kadran_channel"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Tofaş Kadran Servisi",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Tofaş Dijital Kadran Aktif")
            .setContentText("Hız ve saat Bluetooth ile gönderiliyor...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                1,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(1, notification)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGpsUpdates() {
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager?.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            1000L,
            0f,
            this
        )
    }

    override fun onLocationChanged(location: Location) {
        val kmh = (location.speed * 3.6f).toInt()
        currentSpeedKmh = if (kmh < 3) 0 else kmh
    }

    @SuppressLint("MissingPermission")
    private fun startBluetoothLoop() {
        thread(start = true) {
            val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val adapter: BluetoothAdapter? = btManager.adapter
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

            while (isRunning) {
                try {
                    if (btSocket == null || btSocket?.isConnected == false) {
                        val device = adapter?.bondedDevices?.find { it.name == TARGET_DEVICE_NAME }
                        if (device != null) {
                            btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                            btSocket?.connect()
                            outStream = btSocket?.outputStream
                        } else {
                            Thread.sleep(3000)
                            continue
                        }
                    }

                    val timeStr = timeFormat.format(Date())
                    val payload = "$currentSpeedKmh,$timeStr\n"
                    sendRawData(payload)

                    Thread.sleep(1000)
                } catch (e: Exception) {
                    closeBluetooth()
                    Thread.sleep(2000)
                }
            }
        }
    }

    private fun sendRawData(data: String) {
        try {
            outStream?.write(data.toByteArray())
            outStream?.flush()
        } catch (e: Exception) {
            closeBluetooth()
        }
    }

    private fun closeBluetooth() {
        try { outStream?.close() } catch (_: Exception) {}
        try { btSocket?.close() } catch (_: Exception) {}
        outStream = null
        btSocket = null
    }

    override fun onDestroy() {
        isRunning = false
        locationManager?.removeUpdates(this)
        closeBluetooth()
        super.onDestroy()
    }
}
