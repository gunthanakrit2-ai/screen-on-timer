package com.example.screenontimer

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvTimer: TextView
    private lateinit var tvBatteryStatus: TextView

    private val uiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val timeStr = intent?.getStringExtra("formatted_time")
            val batteryPct = intent?.getIntExtra("battery_pct", -1) ?: -1

            if (timeStr != null) tvTimer.text = timeStr
            if (batteryPct != -1) tvBatteryStatus.text = "แบตเตอรี่ปัจจุบัน: $batteryPct%"
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { startTimerService() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvTimer = findViewById(R.id.tvTimer)
        tvBatteryStatus = findViewById(R.id.tvBatteryStatus)
        val btnReset: Button = findViewById(R.id.btnReset)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startTimerService()
            }
        } else {
            startTimerService()
        }

        btnReset.setOnClickListener {
            val resetIntent = Intent(this, ScreenTimerService::class.java).apply {
                action = "ACTION_MANUAL_RESET"
            }
            startService(resetIntent)
        }
    }

    private fun startTimerService() {
        val serviceIntent = Intent(this, ScreenTimerService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter("UPDATE_UI_TIMER")
        ContextCompat.registerReceiver(this, uiReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(uiReceiver)
    }
}
