package com.example.newfeaturetestapp

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View

class DrawView(context: Context) : View(context) {
    public var onStrokeFinished: ((List<PointF>, Int, Int) -> Unit)? = null
    private val paint = Paint().apply {
        color = Color.BLACK
        strokeWidth = 16f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }
    private val path = Path()
    val points = mutableListOf<PointF>()
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                path.moveTo(x, y)
                points.clear()
                points.add(PointF(x, y))
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                path.lineTo(x, y)
                points.add(PointF(x, y))
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                onStrokeFinished?.invoke(points.toList(), width, height)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(path, paint)
    }

    fun clearDrawing() {
        path.reset()
        points.clear()
        invalidate()
    }
}
