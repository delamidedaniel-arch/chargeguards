package com.example.chargeguard

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var armButton: Button
    private lateinit var lockButton: Button
    private lateinit var unlockButton: Button
    private lateinit var backBlock: OnBackPressedCallback
    private var prompting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        status = TextView(this).apply { textSize = 22f; gravity = Gravity.CENTER }
        armButton = Button(this).apply { setOnClickListener { toggleArm() } }
        lockButton = Button(this).apply { text = "Lock app (biometric to unlock)"; setOnClickListener { lockApp() } }
        unlockButton = Button(this).apply { text = "Unlock with biometric"; setOnClickListener { promptUnlock() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(armButton)
            addView(lockButton)
            addView(unlockButton)
        })

        backBlock = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() { /* blocked while locked */ }
        }
        onBackPressedDispatcher.addCallback(this, backBlock)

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
        if (Prefs.isLocked(this)) promptUnlock()
    }

    private fun refresh() {
        val locked = Prefs.isLocked(this)
        val armed = Prefs.isArmed(this)
        backBlock.isEnabled = locked
        if (locked) {
            status.text = "🔒 LOCKED"
            armButton.visibility = View.GONE
            lockButton.visibility = View.GONE
            unlockButton.visibility = View.VISIBLE
        } else {
            status.text = if (armed) "ARMED\nUnplugging the charger will sound the alarm" else "Disarmed"
            armButton.text = if (armed) "Disarm (biometric)" else "Arm"
            armButton.visibility = View.VISIBLE
            lockButton.visibility = View.VISIBLE
            unlockButton.visibility = View.GONE
        }
    }

    private fun lockApp() {
        if (!Biometric.isAvailable(this)) {
            Toast.makeText(this, "Enroll a fingerprint or face first, or you could lock yourself out", Toast.LENGTH_LONG).show()
            return
        }
        Prefs.setLocked(this, true)
        runCatching { startLockTask() } // screen pinning, if enabled in system settings
        refresh()
    }

    private fun promptUnlock() {
        if (prompting) return
        prompting = true
        Biometric.prompt(this, "Unlock ChargeGuard",
            onSuccess = {
                prompting = false
                Prefs.setLocked(this, false)
                runCatching { stopLockTask() }
                refresh()
            },
            onFail = { prompting = false }
        )
    }

    private fun isCharging(): Boolean {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }

    private fun toggleArm() {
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
