package com.example.newfeaturetestapp

import android.annotation.SuppressLint
import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.MotionEvent
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    lateinit var glSurfaceView: GLSurfaceView
    private lateinit var renderer: ParticleRenderer
    private lateinit var shapeText: TextView
    private lateinit var particleText: TextView
    private lateinit var settingsButton: ImageButton
    private lateinit var draw: ImageButton

    @SuppressLint("ClickableViewAccessibility", "MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        shapeText = findViewById(R.id.shapeText)
        particleText = findViewById(R.id.particleText)
        glSurfaceView = findViewById(R.id.glSurfaceView)
        glSurfaceView.setEGLContextClientVersion(2)
        renderer = ParticleRenderer()
        glSurfaceView.setRenderer(renderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        // Xử lý chạm
        glSurfaceView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_MOVE || event.action == MotionEvent.ACTION_DOWN) {
                val x = (event.x / glSurfaceView.width) * 2f - 1f
                val y = -((event.y / glSurfaceView.height) * 2f - 1f)

                renderer.addBrushPoint2(x * 2f, y * 2f, 0f) // scale tùy ý
                true
            } else false
        }
        // Cập nhật UI
        updateShapeText("HÌNH CẦU")
        updateParticleText(4096)
        settingsButton = findViewById(R.id.settingsButton)
        settingsButton.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivityForResult(intent, 1)
        }
        draw = findViewById(R.id.drawButton)
        draw.setOnClickListener {
//            val intent = Intent(this, CustomDrawActivity::class.java)
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            intent.putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this, ParticleWallpaperService::class.java)
            )
            startActivityForResult(intent, 100)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == Activity.RESULT_OK) {
            renderer.updateParticleCount(AppSettings.particleCount)
            renderer.particleSize = AppSettings.pointSize
            renderer.morphSpeed = AppSettings.morphSpeed
            renderer.autoMorph = AppSettings.autoMorph
            renderer.backgroundColor = when (AppSettings.backgroundType) {
                0 -> floatArrayOf(0f, 0f, 0f, 1f) // Đen
                1 -> floatArrayOf(0f, 0.2f, 0.3f, 1f) // Xanh đậm
                2 -> floatArrayOf(0.2f, 0f, 0.3f, 1f) // Tím đậm
                3 -> floatArrayOf(0.3f, 0.2f, 0f, 1f) // Nâu đậm
                else -> floatArrayOf(0f, 0f, 0f, 1f) // Mặc định đen
            }
            renderer.onSurfaceCreated(null, null)
        }
        if (requestCode == 100 && resultCode == Activity.RESULT_OK && data != null) {
            val list = data.getSerializableExtra("stroke_points") as ArrayList<Float>
            val points = mutableListOf<Vector3>()
            for (i in list.indices step 3) {
                points.add(Vector3(list[i], list[i + 1], list[i + 2]))
            }

            glSurfaceView.queueEvent {
                renderer.setStrokePath(points)
            }
            glSurfaceView.requestRender()
        }
    }

    private fun handleTouch(event: MotionEvent) {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                renderer.setDragging(true)
            }

            MotionEvent.ACTION_UP -> {
                renderer.setDragging(false)
            }

            MotionEvent.ACTION_MOVE -> {
                val x = (event.x / glSurfaceView.width) * 2f - 1f
                val y = -((event.y / glSurfaceView.height) * 2f - 1f)
                renderer.updateRotation(x, y)
            }
        }
    }

    override fun onStart() {
        super.onStart()
    }

    fun updateShapeText(shape: String) {
        runOnUiThread {
            shapeText.text = "Hình dạng: $shape"
        }
    }

    private fun updateParticleText(count: Int) {
        runOnUiThread {
            particleText.text = "Số hạt: $count"
        }
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
    }
}