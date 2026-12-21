package com.example.chargeguard

import android.content.Context

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("chargeguard", Context.MODE_PRIVATE)
    fun isArmed(c: Context) = p(c).getBoolean("armed", false)
    fun setArmed(c: Context, v: Boolean) = p(c).edit().putBoolean("armed", v).apply()
    fun isAlarming(c: Context) = p(c).getBoolean("alarming", false)
    fun setAlarming(c: Context, v: Boolean) = p(c).edit().putBoolean("alarming", v).apply()
    fun isLocked(c: Context) = p(c).getBoolean("locked", false)
    fun setLocked(c: Context, v: Boolean) = p(c).edit().putBoolean("locked", v).apply()
}
