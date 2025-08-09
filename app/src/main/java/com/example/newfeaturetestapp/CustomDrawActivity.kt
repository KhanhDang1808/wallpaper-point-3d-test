package com.example.newfeaturetestapp

import android.app.Activity
import android.content.Intent
import android.graphics.PointF
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class CustomDrawActivity : AppCompatActivity() {
    private lateinit var drawView: DrawView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        drawView = DrawView(this)
        setContentView(drawView)
        // Nút xác nhận
        val button = Button(this).apply {
            text = "Tạo hiệu ứng"
            setOnClickListener {
                val normalized = normalizePoints(drawView.points)
                val result = ArrayList<Float>() // X, Y, Z
                normalized.forEach { p ->
                    result.add(p.x)
                    result.add(p.y)
                    result.add(0f) // Z mặc định = 0
                }

                val intent = Intent()
                intent.putExtra("stroke_points", result)
                setResult(Activity.RESULT_OK, intent)
                finish()
            }
        }

        addContentView(button, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = 60
        })
    }

    private fun normalizePoints(points: List<PointF>): MutableList<PointF> {
        val result = mutableListOf<PointF>()
        val w = drawView.width.toFloat()
        val h = drawView.height.toFloat()
        for (p in points) {
            val x = (p.x / w) * 2f - 1f
            val y = (p.y / h)            // dùng làm bán kính
            result.add(PointF(x, y))
        }
        return result
    }

}
