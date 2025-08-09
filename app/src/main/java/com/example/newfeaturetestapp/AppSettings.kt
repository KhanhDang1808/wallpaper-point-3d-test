package com.example.newfeaturetestapp

import android.content.Context

object AppSettings {
    var particleCount = 4096
    var pointSize = 6f
    var colorSpeed = 80f
    var morphSpeed = 4000L // milliseconds
    var autoMorph = true
    var backgroundType = 0 // 0=black, 1=dark blue, 2=dark purple, 3=dark brown
    var fixedShape = 0 // 0=all shapes, 1-6=specific shape

    private const val PREFS_NAME = "ParticleSettings"

    fun saveSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putInt("particleCount", particleCount)
            putFloat("pointSize", pointSize)
            putFloat("colorSpeed", colorSpeed)
            putLong("morphSpeed", morphSpeed)
            putBoolean("autoMorph", autoMorph)
            putInt("backgroundType", backgroundType)
            putInt("fixedShape", fixedShape)
            apply()
        }
    }

    fun loadSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        particleCount = prefs.getInt("particleCount", 4096)
        pointSize = prefs.getFloat("pointSize", 6f)
        colorSpeed = prefs.getFloat("colorSpeed", 80f)
        morphSpeed = prefs.getLong("morphSpeed", 4000L)
        autoMorph = prefs.getBoolean("autoMorph", true)
        backgroundType = prefs.getInt("backgroundType", 0)
        fixedShape = prefs.getInt("fixedShape", 0)
    }

    fun resetToDefaults() {
        particleCount = 4096
        pointSize = 6f
        colorSpeed = 80f
        morphSpeed = 4000L
        autoMorph = true
        backgroundType = 0
        fixedShape = 0
    }
}