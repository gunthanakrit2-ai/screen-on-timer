package com.example.screenontimer

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import java.util.Locale

class ScreenTimerService : Service() {

    private var screenOnSeconds: Long = 0L
    private var isScreenOn: Boolean = true
    private var hasResetAt100: Boolean = false

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isScreenOn) {
                screenOnSeconds++
                saveTime()
                updateNotification()
                sendUpdateBroadcast()
            }
            handler.postDelayed(this, 1000L)
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    saveTime()
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

                    if (level >= 0 && scale > 0) {
                        val batteryPct = (level * 100) / scale
                        val isChargingOrFull = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                                status == BatteryManager.BATTERY_STATUS_FULL

                        if (batteryPct == 100 && isChargingOrFull) {
                            if (!hasResetAt100) {
                                screenOnSeconds = 0L
                                hasResetAt100 = true
                                saveTime()
                                updateNotification()
                            }
                        } else if (batteryPct < 100) {
                            hasResetAt100 = false
                        }
                        sendUpdateBroadcast(batteryPct)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("ScreenTimerPrefs", Context.MODE_PRIVATE)
        screenOnSeconds = prefs.getLong("saved_seconds", 0L)

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        isScreenOn = powerManager.isInteractive

        createNotificationChannel()
        startForeground(1, buildNotification())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        registerReceiver(systemReceiver, filter)

        handler.post(timerRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_MANUAL_RESET") {
            screenOnSeconds = 0L
            saveTime()
            updateNotification()
            sendUpdateBroadcast()
        }
        return START_STICKY
    }

    private fun saveTime() {
        prefs.edit().putLong("saved_seconds", screenOnSeconds).apply()
    }

    private fun formatTime(seconds: Long): String {
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d:%02d", hrs, mins, secs)
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, "ScreenTimerChannel")
            .setContentTitle("Screen On Time (ตั้งแต่ชาร์จ 100%)")
            .setContentText("เวลาใช้งาน: ${formatTime(screenOnSeconds)}")
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, buildNotification())
    }

    private fun sendUpdateBroadcast(batteryPct: Int = -1) {
        val intent = Intent("UPDATE_UI_TIMER").apply {
            setPackage(packageName)
            putExtra("formatted_time", formatTime(screenOnSeconds))
            if (batteryPct != -1) putExtra("battery_pct", batteryPct)
        }
        sendBroadcast(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "ScreenTimerChannel",
                "Screen On Timer Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(systemReceiver)
        handler.removeCallbacks(timerRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
