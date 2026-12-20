package com.example.chargeguard

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class AlarmActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val tv = TextView(this).apply {
            text = "⚠ CHARGER UNPLUGGED\n\nUse your fingerprint / face to stop the alarm"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
        }
        setContentView(LinearLayout(this).apply {
            setBackgroundColor(0xFFB00020.toInt())
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(tv)
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* blocked */ }
        })
    }

    override fun onResume() {
        super.onResume()
        askBiometric()
    }

    private fun askBiometric() {
        if (!Prefs.isAlarming(this)) { finish(); return }
        Biometric.prompt(
            this, "Stop alarm",
            onSuccess = {
                Prefs.setArmed(this, false)
                startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
                finish()
            },
            onFail = { handler.postDelayed({ if (!isFinishing) askBiometric() }, 800) }
        )
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
