package com.example.newfeaturetestapp

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder

class ParticleWallpaperService : WallpaperService() {
    override fun onCreateEngine() = ParticleGLEngine()

    inner class ParticleGLEngine : Engine() {
        private lateinit var glSurfaceView: GLSurfaceView
        private lateinit var renderer: ParticleRenderer

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)

            setTouchEventsEnabled(true)   // <-- bắt buộc

            glSurfaceView = object : GLSurfaceView(this@ParticleWallpaperService) {
                override fun getHolder(): SurfaceHolder = surfaceHolder
            }.apply {
                setEGLContextClientVersion(2)
                renderer = ParticleRenderer()
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        }

        // quan trọng: nhận touch ở Engine, không dùng setOnTouchListener
        override fun onTouchEvent(event: MotionEvent) {
            if (!::glSurfaceView.isInitialized || !::renderer.isInitialized) return
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN,
                MotionEvent.ACTION_MOVE -> {
                    val x = event.x
                    val y = event.y
                    // đẩy công việc vào GL thread để an toàn
                    glSurfaceView.queueEvent {
                        renderer.applyAttractToTouchPoint(x, y)
                    }
                }
            }
            super.onTouchEvent(event)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (!::glSurfaceView.isInitialized) return
            if (visible) glSurfaceView.onResume() else glSurfaceView.onPause()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            // cập nhật kích thước cho renderer để convert tọa độ touch đúng
            glSurfaceView.queueEvent {
                if (::renderer.isInitialized) {
                    renderer.screenWidth = width.toFloat()
                    renderer.screenHeight = height.toFloat()
                }
            }
        }

        override fun onDestroy() {
            if (::glSurfaceView.isInitialized) glSurfaceView.onPause()
            super.onDestroy()
        }
    }
}

