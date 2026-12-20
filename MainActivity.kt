package com.example.chargeguard

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply { textSize = 22f; gravity = Gravity.CENTER }
        button = Button(this).apply { setOnClickListener { toggle() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(button)
        })
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.isAlarming(this)) {
            startActivity(Intent(this, AlarmActivity::class.java)); return
        }
        refresh()
    }

    private fun refresh() {
        val armed = Prefs.isArmed(this)
        status.text = if (armed) "ARMED\nUnplugging the charger will sound the alarm" else "Disarmed"
        button.text = if (armed) "Disarm (biometric)" else "Arm"
    }

        private fun isCharging(): Boolean {
        val i = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }
    private fun toggle() {
        if (Prefs.isArmed(this)) {
            Biometric.prompt(this, "Disarm ChargeGuard", onSuccess = {
                Prefs.setArmed(this, false)
                startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
                refresh()
            })
            return
        }
        if (!Biometric.isAvailable(this)) {
            Toast.makeText(this, "Enroll a fingerprint or face in system settings first", Toast.LENGTH_LONG).show()
            return
        }
        if (!isCharging()) {
            Toast.makeText(this, "Plug in the charger first, then arm", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= 34 &&
            !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        ) {
            Toast.makeText(this, "Allow full-screen notifications for this app", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            return
        }
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Set battery usage to Unrestricted so the alarm isn't killed", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        Prefs.setArmed(this, true)
        ContextCompat.startForegroundService(this, Intent(this, AlarmService::class.java))
        refresh()
    }
}
