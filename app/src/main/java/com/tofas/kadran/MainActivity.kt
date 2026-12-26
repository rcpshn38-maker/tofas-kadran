package com.tofas.kadran

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            Toast.makeText(this, "İzinler tamam, Başlat'a basabilirsin.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Konum ve Bluetooth izinleri gerekli!", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
        }

        val btnStart = Button(this).apply {
            text = "KADRAN SERVİSİNİ BAŞLAT"
            textSize = 18f
            setOnClickListener { sendServiceAction(GpsBtService.ACTION_START) }
        }

        val btnReset = Button(this).apply {
            text = "GÜNLÜK KM SIFIRLA"
            textSize = 18f
            setOnClickListener {
                sendServiceAction(GpsBtService.ACTION_RESET_TRIP)
                Toast.makeText(this@MainActivity, "Sıfırlama komutu yollandı", Toast.LENGTH_SHORT).show()
            }
        }

        val btnStop = Button(this).apply {
            text = "SERVİSİ DURDUR"
            textSize = 18f
            setOnClickListener { sendServiceAction(GpsBtService.ACTION_STOP) }
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 24, 0, 24) }

        layout.addView(btnStart, params)
        layout.addView(btnReset, params)
        layout.addView(btnStop, params)
        setContentView(layout)

        requestRequiredPermissions()
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, GpsBtService::class.java).apply { this.action = action }
        if (action == GpsBtService.ACTION_START) {
            ContextCompat.startForegroundService(this, intent)
            Toast.makeText(this, "Servis başlatıldı, ekranı kilitleyebilirsin.", Toast.LENGTH_SHORT).show()
        } else {
            startService(intent)
        }
    }
}
