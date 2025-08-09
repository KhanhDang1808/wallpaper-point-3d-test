package com.example.newfeaturetestapp

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var particleCountSlider: SeekBar
    private lateinit var particleCountText: TextView
    private lateinit var pointSizeSlider: SeekBar
    private lateinit var pointSizeText: TextView
    private lateinit var colorSpeedSlider: SeekBar
    private lateinit var colorSpeedText: TextView
    private lateinit var morphSpeedSlider: SeekBar
    private lateinit var morphSpeedText: TextView
    private lateinit var autoMorphSwitch: Switch
    private lateinit var backgroundColorSpinner: Spinner
    private lateinit var shapeSpinner: Spinner
    private lateinit var applyButton: Button
    private lateinit var resetButton: Button
    private lateinit var backButton: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        initViews()
        loadCurrentSettings()
        setupListeners()
    }

    private fun initViews() {
        particleCountSlider = findViewById(R.id.particleCountSlider)
        particleCountText = findViewById(R.id.particleCountText)
        pointSizeSlider = findViewById(R.id.pointSizeSlider)
        pointSizeText = findViewById(R.id.pointSizeText)
        colorSpeedSlider = findViewById(R.id.colorSpeedSlider)
        colorSpeedText = findViewById(R.id.colorSpeedText)
        morphSpeedSlider = findViewById(R.id.morphSpeedSlider)
        morphSpeedText = findViewById(R.id.morphSpeedText)
        autoMorphSwitch = findViewById(R.id.autoMorphSwitch)
        backgroundColorSpinner = findViewById(R.id.backgroundColorSpinner)
        shapeSpinner = findViewById(R.id.shapeSpinner)
        applyButton = findViewById(R.id.applyButton)
        resetButton = findViewById(R.id.resetButton)
        backButton = findViewById(R.id.backButton)

        // Setup spinners
        val backgroundColors = arrayOf("Đen", "Xanh đậm", "Tím đậm", "Nâu đậm")
        backgroundColorSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, backgroundColors)

        val shapes = arrayOf("Tất cả", "Chỉ hình cầu", "Chỉ hình xuyến", "Chỉ xoắn ốc", "Chỉ hình lập phương", "Chỉ thiên hà", "Chỉ trái tim")
        shapeSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, shapes)
    }

    private fun loadCurrentSettings() {
        // Particle count (1024-8192)
        particleCountSlider.max = 7168 // 8192-1024
        particleCountSlider.progress = AppSettings.particleCount - 1024
        particleCountText.text = "${AppSettings.particleCount} hạt"

        // Point size (2-12)
        pointSizeSlider.max = 10 // 12-2
        pointSizeSlider.progress = (AppSettings.pointSize - 2f).toInt()
        pointSizeText.text = "${AppSettings.pointSize.toInt()}"

        // Color speed (20-200)
        colorSpeedSlider.max = 180 // 200-20
        colorSpeedSlider.progress = (AppSettings.colorSpeed - 20f).toInt()
        colorSpeedText.text = "${AppSettings.colorSpeed.toInt()}"

        // Morph speed (1-10 seconds)
        morphSpeedSlider.max = 9 // 10-1
        morphSpeedSlider.progress = (AppSettings.morphSpeed / 1000 - 1).toInt()
        morphSpeedText.text = "${AppSettings.morphSpeed / 1000}s"

        autoMorphSwitch.isChecked = AppSettings.autoMorph
        backgroundColorSpinner.setSelection(AppSettings.backgroundType)
        shapeSpinner.setSelection(AppSettings.fixedShape)
    }

    private fun setupListeners() {
        particleCountSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val count = progress + 1024
                particleCountText.text = "$count hạt"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        pointSizeSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val size = progress + 2
                pointSizeText.text = "$size"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        colorSpeedSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val speed = progress + 20
                colorSpeedText.text = "$speed"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        morphSpeedSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val seconds = progress + 1
                morphSpeedText.text = "${seconds}s"
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        applyButton.setOnClickListener {
            saveSettings()
            setResult(Activity.RESULT_OK)
            finish()
        }

        resetButton.setOnClickListener {
            resetToDefaults()
        }

        backButton.setOnClickListener {
            finish()
        }
    }

    private fun saveSettings() {
        AppSettings.particleCount = particleCountSlider.progress + 1024
        AppSettings.pointSize = (pointSizeSlider.progress + 2).toFloat()
        AppSettings.colorSpeed = (colorSpeedSlider.progress + 20).toFloat()
        AppSettings.morphSpeed = (morphSpeedSlider.progress + 1) * 1000L
        AppSettings.autoMorph = autoMorphSwitch.isChecked
        AppSettings.backgroundType = backgroundColorSpinner.selectedItemPosition
        AppSettings.fixedShape = shapeSpinner.selectedItemPosition

        AppSettings.saveSettings(this)

        Toast.makeText(this, "Đã lưu cài đặt!", Toast.LENGTH_SHORT).show()
    }

    private fun resetToDefaults() {
        AppSettings.resetToDefaults()
        loadCurrentSettings()
        Toast.makeText(this, "Đã khôi phục mặc định!", Toast.LENGTH_SHORT).show()
    }
}
