package com.example.newfeaturetestapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class ParticleRenderer() : GLSurfaceView.Renderer {
    private var particleCount = 4096
    private var positions: FloatArray
    private var colors: FloatArray
    private var targetPositions: FloatArray
    private var initialPositions: FloatArray
    var screenWidth = 1080f
    var screenHeight = 1920f

    init {
        positions = FloatArray(particleCount * 3)
        colors = FloatArray(particleCount * 3)
        targetPositions = FloatArray(particleCount * 3)
        initialPositions = FloatArray(particleCount * 3)
        updateParticleCount(AppSettings.particleCount)
    }
    // Trong ParticleRenderer
    fun setStrokePath(path: List<Vector3>, radius: Float = 0.12f, radialSegments: Int = 24) {
        // Log để chắc chắn nhận đủ điểm
        Log.d("Stroke", "setStrokePath points=${path.size}")

        // Không morph khi vẽ theo nét
        autoMorph = false
        isMorphing = false

        // Lưu path
        strokePath.clear()
        strokePath.addAll(path)

        // Tạo mesh hạt dạng ống theo nét vẽ
        generate3DStrokeFromPath(radius, radialSegments)

        // Đồng bộ buffer + mảng morph cùng kích thước mới
        initialPositions = positions.copyOf()
        targetPositions  = positions.copyOf()
        setupBuffers()
    }

    // Phương thức để cập nhật số lượng hạt
    fun updateParticleCount(newCount: Int) {
        if (newCount != particleCount) {
            particleCount = newCount
            positions = FloatArray(particleCount * 3)
            colors = FloatArray(particleCount * 3)
            targetPositions = FloatArray(particleCount * 3)
            initialPositions = FloatArray(particleCount * 3)
            initializeParticles()
            setupBuffers()
        }
    }

    private var customColor = floatArrayOf(1f, 1f, 1f)
    var particleSize = AppSettings.pointSize

    private fun addSwirlEffect(strength: Float = 1f) {
        if (isCustomMode) {
            for (i in positions.indices step 3) {
                val x = positions[i]
                val y = positions[i + 1]
                val distance = sqrt(x * x + y * y)
                val angle = atan2(y, x) + strength * time
                positions[i] = cos(angle) * distance
                positions[i + 1] = sin(angle) * distance
            }
        }
    }

    private fun addExplodeEffect(strength: Float = 1f) {
        if (isCustomMode) {
            for (i in positions.indices step 3) {
                val x = positions[i]
                val y = positions[i + 1]
                val z = positions[i + 2]
                positions[i] = x + strength * Random.nextFloat() * 2 - 1
                positions[i + 1] = y + strength * Random.nextFloat() * 2 - 1
                positions[i + 2] = z + strength * Random.nextFloat() * 2 - 1
            }
        }
    }

    private fun addGravityEffect(strength: Float = 1f) {
        if (isCustomMode) {
            for (i in positions.indices step 3) {
                positions[i + 1] -= strength * time * 0.1f // Di chuyển theo trục Y
            }
        }
    }

    // Phương thức để tạo hiệu ứng chuyển màu
    fun addColorTransition(startColor: FloatArray, endColor: FloatArray, duration: Float = 5f) {
        if (isCustomMode) {
            val progress = (time % duration) / duration
            for (i in colors.indices step 3) {
                colors[i] = startColor[0] + (endColor[0] - startColor[0]) * progress
                colors[i + 1] = startColor[1] + (endColor[1] - startColor[1]) * progress
                colors[i + 2] = startColor[2] + (endColor[2] - startColor[2]) * progress
            }
        }
    }

    // Phương thức để tạo hiệu ứng ripples
    fun addRippleEffect(centerX: Float, centerY: Float, radius: Float = 1f, strength: Float = 1f) {
        if (isCustomMode) {
            for (i in positions.indices step 3) {
                val x = positions[i]
                val y = positions[i + 1]
                val dx = x - centerX
                val dy = y - centerY
                val distance = sqrt(dx * dx + dy * dy)

                if (distance < radius) {
                    val angle = atan2(dy, dx)
                    val wave = sin(distance * 10f - time * 20f) * strength
                    positions[i] = centerX + cos(angle) * (distance + wave)
                    positions[i + 1] = centerY + sin(angle) * (distance + wave)
                }
            }
        }
    }

    private lateinit var positionBuffer: FloatBuffer
    private lateinit var colorBuffer: FloatBuffer

    private var currentEffects = mutableSetOf<Effect>()

    enum class Effect {
        SWIRL, EXPLODE, GRAVITY, COLOR_TRANSITION, RIPPLE
    }

    fun toggleEffect(effect: Effect, enable: Boolean) {
        if (enable) {
            currentEffects.add(effect)
        } else {
            currentEffects.remove(effect)
        }
    }

    private fun updateEffects() {
        if (isCustomMode) {
            currentEffects.forEach { effect ->
                when (effect) {
                    Effect.SWIRL -> addSwirlEffect()
                    Effect.EXPLODE -> addExplodeEffect()
                    Effect.GRAVITY -> addGravityEffect()
                    Effect.COLOR_TRANSITION -> {
                        val startColor = floatArrayOf(
                            Random.nextFloat(),
                            Random.nextFloat(),
                            Random.nextFloat()
                        )
                        val endColor = floatArrayOf(
                            Random.nextFloat(),
                            Random.nextFloat(),
                            Random.nextFloat()
                        )
                        addColorTransition(startColor, endColor)
                    }

                    Effect.RIPPLE -> {
                        // Tạo gợn sóng ở trung tâm
                        addRippleEffect(0f, 0f, 2f, 0.5f)
                    }
                }
            }
        }
    }

    private var program = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private var mvpMatrixHandle = 0
    private var pointSizeHandle = 0

    private val mvpMatrix = FloatArray(16)
    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    private var targetRotationX = 0f
    private var targetRotationY = 0f
    private var currentRotationX = 0f
    private var currentRotationY = 0f
    private var isDragging = false
    private var time = 0f

    private var morphProgress = 0f
    private var isMorphing = false
    private var currentShapeIndex = 0
    private var lastMorphTime = 0L
    var morphSpeed = AppSettings.morphSpeed // Tốc độ morph từ SettingsActivity
    var autoMorph = AppSettings.autoMorph // Tự động morph từ SettingsActivity
    var backgroundColor = floatArrayOf(0f, 0f, 0f, 1f) // Màu nền mặc định (đen)

    private val shapeNames = arrayOf(
        "HÌNH CẦU",
        "Khanh",
        "HÌNH XUYẾN",
        "XOẮN ỐC",
        "HÌNH LẬP PHƯƠNG",
        "THIÊN HÀ",
        "TRÁI TIM",
        "HÌNH NÓN",
        "HÌNH TRỤ",
        "CHỮ SỐ 8",
        "HÌNH SIN", "1", "2", "3", "4", "5",
        "6", "7", "8", "9", "10",
        "11", "12", "13", "14", "15", "16", "17", "18", "19",
        "20", "21", "23", "24", "25", "26", "27",
    )

    private val vertexShaderCode = """
        attribute vec4 vPosition;
        attribute vec4 vColor;
        uniform mat4 uMVPMatrix;
        varying vec4 fColor;
        
        void main() {
            gl_Position = uMVPMatrix * vPosition;
            gl_PointSize = 6.0; // Tăng từ 4.0 lên 6.0 để điểm lớn và rõ hơn
            fColor = vColor;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec4 fColor;
        uniform float uPointSize; // Thêm uniform cho kích thước điểm
        
        void main() {
            float distance = length(gl_PointCoord - vec2(0.5, 0.5));
            if (distance > 0.5) {
                discard;
            }
            // Làm điểm sắc nét hơn với độ mờ giảm chậm
            float alpha = 1.0 - smoothstep(0.0, 0.4, distance);
            gl_FragColor = vec4(fColor.rgb, alpha * fColor.a);
        }
    """.trimIndent()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        when (AppSettings.backgroundType) {
            0 -> GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f) // Đen
            1 -> GLES20.glClearColor(0.0f, 0.2f, 0.3f, 1.0f) // Xanh đậm
            2 -> GLES20.glClearColor(0.2f, 0.0f, 0.3f, 1.0f) // Tím đậm
            3 -> GLES20.glClearColor(0.3f, 0.2f, 0.0f, 1.0f) // Nâu đậm
            else -> GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f) // Mặc định đen
        }
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        program = createShaderProgram(vertexShaderCode, fragmentShaderCode)

        positionHandle = GLES20.glGetAttribLocation(program, "vPosition")
        colorHandle = GLES20.glGetAttribLocation(program, "vColor")
        mvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        pointSizeHandle = GLES20.glGetUniformLocation(program, "uPointSize")
        GLES20.glUniform1f(pointSizeHandle, particleSize)

        initializeParticles()
        setupBuffers()
    }

    fun applyAttractToTouchPoint(x: Float, y: Float) {
        // Convert từ screen space về clip space (-1 đến 1)
        val touchX = (x / screenWidth) * 2f - 1f
        val touchY = -((y / screenHeight) * 2f - 1f)

        // Giả sử điểm chạm nằm ở mặt Z = 0 trong world space
        val attractPoint = floatArrayOf(touchX * 3f, touchY * 3f, 0f)

        for (i in 0 until particleCount) {
            val px = positions[i * 3]
            val py = positions[i * 3 + 1]
            val pz = positions[i * 3 + 2]

            val dx = attractPoint[0] - px
            val dy = attractPoint[1] - py
            val dz = attractPoint[2] - pz

            val distance = sqrt(dx * dx + dy * dy + dz * dz)

            // Chỉ hút nếu gần (giống slime mềm)
            if (distance < 2f) {
                val force = (1f - distance / 2f) * 0.1f // càng gần càng mạnh
                positions[i * 3] += dx * force
                positions[i * 3 + 1] += dy * force
                positions[i * 3 + 2] += dz * force
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.toFloat()
        screenHeight = height.toFloat()
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.toFloat()
        Matrix.perspectiveM(projectionMatrix, 0, 45f, ratio, 1f, 20f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        time += 0.016f // ~60fps
        if (autoMorph) {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastMorphTime > morphSpeed) {
                morphToNextShape()
                lastMorphTime = currentTime
            }
        }
        updateAnimation()
        updateColors()
        updateBuffers()
        drawParticles()
    }

    private fun initializeParticles() {
        generateSphereShape()
        initialPositions = positions.copyOf()
        targetPositions = positions.copyOf()
    }


    private fun setupBuffers() {
        positionBuffer = ByteBuffer.allocateDirect(positions.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(positions)
                position(0)
            }

        colorBuffer = ByteBuffer.allocateDirect(colors.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(colors)
                position(0)
            }
    }

    private fun updateAnimation() {
        currentRotationX += (targetRotationX - currentRotationX) * 0.05f
        currentRotationY += (targetRotationY - currentRotationY) * 0.05f
        if (!isDragging) {
            currentRotationY += 0.01f
            currentRotationX = sin(time * 0.5f) * 0.1f
        }

        // Morphing animation
        if (isMorphing && morphProgress < 1f) {
            morphProgress += 0.02f
            val easeProgress = 0.5f - cos(morphProgress * PI.toFloat()) / 2f

            val minSize = minOf(positions.size, initialPositions.size, targetPositions.size)
            for (i in 0 until minSize) {
                positions[i] =
                    initialPositions[i] + (targetPositions[i] - initialPositions[i]) * easeProgress
            }
            if (morphProgress >= 1f) {
                isMorphing = false
            }
        }
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 6f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, currentRotationX * 57.2958f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, currentRotationY * 57.2958f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, mvpMatrix, 0)
    }

    private fun updateColors() {
        for (i in 0 until particleCount) {
            val hue =
                ((i.toFloat() / particleCount) * 360f + time * 80f) % 360f // Tăng tốc độ từ 50f lên 80f
            val rgb = hsvToRgb(hue, 1f, 1f) // Độ bão hòa và độ sáng tối đa
            colors[i * 3] = rgb[0]
            colors[i * 3 + 1] = rgb[1]
            colors[i * 3 + 2] = rgb[2]
        }
    }

    private fun updateBuffers() {
        if (positions.size > positionBuffer.capacity()) {
            positionBuffer = ByteBuffer.allocateDirect(positions.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
        }
        if (colors.size > colorBuffer.capacity()) {
            colorBuffer = ByteBuffer.allocateDirect(colors.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
        }

        positionBuffer.put(positions).position(0)
        colorBuffer.put(colors).position(0)
    }

    var strokePath = mutableListOf<Vector3>()
    fun addBrushPoint2(x: Float, y: Float, z: Float = 0f) {
        isCustomMode = true
        strokePath.add(Vector3(x, y, z))
        generate3DStrokeFromPath()
        setupBuffers()
    }

    fun generate3DStrokeFromPath(radius: Float = 0.05f, radialSegments: Int = 10) {
        if (strokePath.size < 2) return

        val segments = strokePath.size - 1
        val totalParticles = segments * radialSegments
        particleCount = totalParticles
        positions = FloatArray(totalParticles * 3)
        colors = FloatArray(totalParticles * 3)

        var index = 0
        for (i in 0 until segments) {
            val start = strokePath[i]
            val end = strokePath[i + 1]
            val dir = normalize(Vector3(end.x - start.x, end.y - start.y, end.z - start.z))

            // Tính 2 vector vuông góc với hướng di chuyển (tạo mặt phẳng xoay)
            val up = Vector3(0f, 1f, 0f)
            var right = cross(dir, up)
            if (length(right) < 0.001f) right = cross(dir, Vector3(1f, 0f, 0f))
            right = normalize(right)
            val forward = cross(right, dir)

            for (j in 0 until radialSegments) {
                val angle = 2f * Math.PI.toFloat() * j / radialSegments
                val cosA = cos(angle)
                val sinA = sin(angle)

                val offset = Vector3(
                    right.x * cosA + forward.x * sinA,
                    right.y * cosA + forward.y * sinA,
                    right.z * cosA + forward.z * sinA
                )

                val px = start.x + offset.x * radius
                val py = start.y + offset.y * radius
                val pz = start.z + offset.z * radius

                positions[index * 3] = px
                positions[index * 3 + 1] = py
                positions[index * 3 + 2] = pz

                // Màu ngẫu nhiên
                colors[index * 3] = Random.nextFloat()
                colors[index * 3 + 1] = Random.nextFloat()
                colors[index * 3 + 2] = Random.nextFloat()

                index++
            }
        }
        setupBuffers()
    }

    fun normalize(v: Vector3): Vector3 {
        val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
        if (len == 0f) return Vector3(0f, 0f, 0f)
        return Vector3(v.x / len, v.y / len, v.z / len)
    }

    fun cross(a: Vector3, b: Vector3): Vector3 {
        return Vector3(
            a.y * b.z - a.z * b.y,
            a.z * b.x - a.x * b.z,
            a.x * b.y - a.y * b.x
        )
    }

    fun length(v: Vector3): Float {
        return sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
    }

    private fun drawParticles() {
        GLES20.glUseProgram(program)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, positionBuffer)

        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, 0, colorBuffer)

        GLES20.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(pointSizeHandle, particleSize) // Áp dụng kích thước điểm

        if (isCustomMode && customShape.isNotEmpty()) {
            val customPositions = FloatArray(customShape.size * 3)
            val customColors = FloatArray(customShape.size * 3)

            for (i in customShape.indices) {
                val point = customShape[i]
                customPositions[i * 3] = point.x
                customPositions[i * 3 + 1] = point.y
                customPositions[i * 3 + 2] = 0f

                customColors[i * 3] = customColor[0]
                customColors[i * 3 + 1] = customColor[1]
                customColors[i * 3 + 2] = customColor[2]
            }

            val customPositionBuffer = ByteBuffer.allocateDirect(customPositions.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(customPositions)
                    position(0)
                }

            val customColorBuffer = ByteBuffer.allocateDirect(customColors.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(customColors)
                    position(0)
                }

            GLES20.glVertexAttribPointer(
                positionHandle,
                3,
                GLES20.GL_FLOAT,
                false,
                0,
                customPositionBuffer
            )
            GLES20.glVertexAttribPointer(
                colorHandle,
                3,
                GLES20.GL_FLOAT,
                false,
                0,
                customColorBuffer
            )

            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, customShape.size)
        } else {
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
        }

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }

    private fun morphToNextShape() {
        if (isMorphing) return
        isMorphing = true
        morphProgress = 0f

        // THAY ĐOẠN LỖI NÀY:
        // System.arraycopy(positions, 0, initialPositions, 0, positions.size)

        // BẰNG:
        initialPositions = positions.copyOf()
        targetPositions = FloatArray(positions.size)

        currentShapeIndex = (currentShapeIndex + 1) % shapeNames.size

        when (shapeNames[currentShapeIndex]) {
            "HÌNH CẦU" -> generateSphereShape(targetPositions)
            "Khanh" -> {
                generateTextShape(targetPositions, "KHANH")
            }

            "HÌNH XUYẾN" -> generateTorusShape(targetPositions)
            "XOẮN ỐC" -> generateHelixShape(targetPositions)
            "HÌNH LẬP PHƯƠNG" -> generateCubeShape(targetPositions)
            "THIÊN HÀ" -> generateGalaxyShape(targetPositions)
            "TRÁI TIM" -> generateHeartShape(targetPositions)
            "HÌNH NÓN" -> generateConeShape(targetPositions)
            "HÌNH TRỤ" -> generateCylinderShape(targetPositions)
            "CHỮ SỐ 8" -> generateInfinityShape(targetPositions)
            "HÌNH SIN" -> generateSineWaveShape(targetPositions)
            "1" -> generateTwistedTorusShape(targetPositions)
            "2" -> generateDNAShape(targetPositions)
            "3" -> generateBulbShape(targetPositions)
            "4" -> generateHourglassShape(targetPositions)
            "5" -> generateAppleShape(targetPositions)
            "6" -> generateButterflyShape(targetPositions)
            "7" -> generateCloudShape(targetPositions)
            "8" -> generateLeafShape(targetPositions)
            "9" -> generateShellShape(targetPositions)
            "10" -> generateSpiralConeShape(targetPositions)
            "11" -> generateLayeredCylinderShape(targetPositions)
            "12" -> generateStarburstShape(targetPositions)
            "13" -> generateRoseShape(targetPositions)
            "14" -> generateTentacleShape(targetPositions)
            "15" -> generateBubblesShape(targetPositions)
            "16" -> generateBrainSwirlShape(targetPositions)
            "17" -> generateWobblyTorusShape(targetPositions)
            "18" -> generateFireworkShape(targetPositions)
            "19" -> generateJellyDropShape(targetPositions)
            "20" -> generateWingShape(targetPositions)
            "21" -> generateDnaShape(targetPositions)
            "22" -> generateWaveShape(targetPositions)
            "23" -> generateCurvedMaskShape(targetPositions)
            "24" -> generateTearDropShape(targetPositions)
            "25" -> generateCometShape(targetPositions)
            "26" -> generateSpiralGalaxyShape(targetPositions)
            "27" -> generateJellyCubeShape(targetPositions)

        }

        setupBuffers()
//        activity.updateShapeText(shapeNames[currentShapeIndex])
    }
    private fun generateJellyCubeShape(output: FloatArray) {
        val size = particleCount.toDouble().pow(1.0 / 3).toInt()
        var index = 0
        for (x in 0 until size) {
            for (y in 0 until size) {
                for (z in 0 until size) {
                    if (index >= particleCount) break

                    output[index * 3] = (x / size.toFloat() - 0.5f) * 1.2f
                    output[index * 3 + 1] = (y / size.toFloat() - 0.5f) * 1.2f
                    output[index * 3 + 2] = (z / size.toFloat() - 0.5f) * 1.2f
                    index++
                }
            }
        }
    }

    private fun generateSpiralGalaxyShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = i.toFloat() / particleCount * 4f * PI.toFloat()
            val radius = t * 0.2f
            val spread = 0.1f * Random.nextFloat()

            output[i * 3] = radius * cos(t) + spread
            output[i * 3 + 1] = 0.01f * sin(5 * t)
            output[i * 3 + 2] = radius * sin(t) + spread
        }
    }

    private fun generateCometShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = i.toFloat() / particleCount
            val x = -t
            val y = 0.05f * sin(t * 30f)
            val z = 0.05f * cos(t * 30f)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateTearDropShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val r = Random.nextFloat()
            val theta = Random.nextFloat() * 2f * PI.toFloat()
            val x = r * sin(theta)
            val y = 1f - r * r
            val z = r * cos(theta)

            output[i * 3] = x * 0.3f
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z * 0.3f
        }
    }

    private fun generateCurvedMaskShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val r = Random.nextFloat()
            val x = r * cos(angle)
            val y = r * sin(angle)
            val z = 0.3f * x * y

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateWaveShape(output: FloatArray) {
        val cols = sqrt(particleCount.toFloat()).toInt()
        for (i in 0 until particleCount) {
            val x = (i % cols) / cols.toFloat() * 2f - 1f
            val y = (i / cols) / cols.toFloat() * 2f - 1f
            val z = 0.1f * sin(10 * (x * x + y * y))

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateDnaShape(output: FloatArray) {
        for (i in 0 until particleCount step 2) {
            val t = (i.toFloat() / particleCount) * 4f * PI.toFloat()
            val x = 0.3f * cos(t)
            val y = (t / PI.toFloat()) - 2f
            val z = 0.3f * sin(t)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z

            output[(i + 1) * 3] = -x
            output[(i + 1) * 3 + 1] = y
            output[(i + 1) * 3 + 2] = -z
        }
    }

    private fun generateWingShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 2f * PI.toFloat()
            val wing = sin(t * 3f) * (1f - t / (2f * PI.toFloat()))
            output[i * 3] = t / PI.toFloat() - 1f
            output[i * 3 + 1] = wing
            output[i * 3 + 2] = 0.2f * sin(t * 2f)
        }
    }

    private fun generateJellyDropShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val radius = 0.3f + 0.1f * sin(6 * angle)
            val y = Random.nextFloat()

            output[i * 3] = radius * cos(angle)
            output[i * 3 + 1] = y * y // Giọt dạng parabol
            output[i * 3 + 2] = radius * sin(angle)
        }
    }

    private fun generateFireworkShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = Random.nextFloat() * 2f * PI.toFloat()
            val u = Random.nextFloat() * PI.toFloat()
            val r = 0.3f + Random.nextFloat() * 0.3f

            output[i * 3] = r * sin(u) * cos(t)
            output[i * 3 + 1] = r * sin(u) * sin(t)
            output[i * 3 + 2] = r * cos(u)
        }
    }

    private fun generateWobblyTorusShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val u = Random.nextFloat() * 2f * PI.toFloat()
            val v = Random.nextFloat() * 2f * PI.toFloat()
            val r = 0.4f + 0.1f * sin(6 * u)

            output[i * 3] = (1f + r * cos(v)) * cos(u)
            output[i * 3 + 1] = (1f + r * cos(v)) * sin(u)
            output[i * 3 + 2] = r * sin(v)
        }
    }

    private fun generateBrainSwirlShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = i.toFloat() / particleCount * 4f * PI.toFloat()
            val radius = 0.4f + 0.1f * sin(6 * t)

            output[i * 3] = radius * cos(t)
            output[i * 3 + 1] = radius * sin(t)
            output[i * 3 + 2] = 0.1f * cos(12 * t)
        }
    }

    private fun generateBubblesShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val radius = Random.nextFloat() * 0.3f
            val height = Random.nextFloat() * 2f - 1f

            output[i * 3] = radius * cos(angle)
            output[i * 3 + 1] = height
            output[i * 3 + 2] = radius * sin(angle)
        }
    }

    private fun generateTentacleShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = (i % 12) * 2f * PI.toFloat() / 12
            val t = i / 12f * 0.1f
            val r = 0.4f

            output[i * 3] = r * t * cos(angle) + 0.05f * sin(t * 20f)
            output[i * 3 + 1] = t * 2f - 1f
            output[i * 3 + 2] = r * t * sin(angle) + 0.05f * cos(t * 20f)
        }
    }

    private fun generateRoseShape(output: FloatArray) {
        val k = 5
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 2 * PI.toFloat()
            val r = cos(k * t)

            val x = r * cos(t)
            val y = r * sin(t)
            val z = sin(3 * t) * 0.1f

            output[i * 3] = x * 0.7f
            output[i * 3 + 1] = y * 0.7f
            output[i * 3 + 2] = z
        }
    }

    private fun generateStarburstShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle1 = Random.nextFloat() * 2 * PI.toFloat()
            val angle2 = Random.nextFloat() * PI.toFloat()
            val radius = Random.nextFloat()

            val x = radius * sin(angle2) * cos(angle1)
            val y = radius * sin(angle2) * sin(angle1)
            val z = radius * cos(angle2)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateLayeredCylinderShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val y = (i % 100) * 0.01f - 0.5f
            val r = 0.4f + 0.1f * sin(y * 10f)

            output[i * 3] = r * cos(angle)
            output[i * 3 + 1] = y
            output[i * 3 + 2] = r * sin(angle)
        }
    }

    private fun generateSpiralConeShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 8f * PI.toFloat()
            val r = t / (8f * PI.toFloat())

            output[i * 3] = r * cos(t)
            output[i * 3 + 1] = r * sin(t)
            output[i * 3 + 2] = 1f - r
        }
    }

    private fun generateShellShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val u = Random.nextFloat() * 2f * PI.toFloat()
            val v = Random.nextFloat() * PI.toFloat()

            val x = (1f - cos(v)) * cos(u)
            val y = (1f - cos(v)) * sin(u)
            val z = cos(v) + log10(v + 1.1f)

            output[i * 3] = x * 0.4f
            output[i * 3 + 1] = y * 0.4f
            output[i * 3 + 2] = z * 0.4f
        }
    }

    private fun generateLeafShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * PI.toFloat()
            val r = 0.5f * (1f - cos(2 * t))
            val x = r * sin(t)
            val y = r * cos(t)
            val z = 0.05f * sin(5 * t)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateCloudShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val x = Random.nextFloat() * 2f - 1f
            val y = Random.nextFloat() * 0.5f - 0.25f
            val z = Random.nextFloat() * 0.4f - 0.2f

            output[i * 3] = x * exp(-x * x)
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z * exp(-z * z)
        }
    }

    private fun generateButterflyShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 12f * PI.toFloat()
            val r = exp(cos(t)) - 2f * cos(4 * t) + sin(t / 12f).pow(5)

            val x = sin(t) * r * 0.1f
            val y = cos(t) * r * 0.1f
            val z = sin(2 * t) * 0.05f

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateAppleShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val theta = Random.nextFloat() * 2 * PI.toFloat()
            val phi = Random.nextFloat() * PI.toFloat()

            val r = 0.5f * (1 - sin(phi)) + 0.1f
            val x = r * sin(phi) * cos(theta)
            val y = r * cos(phi)
            val z = r * sin(phi) * sin(theta)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateHourglassShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = i.toFloat() / particleCount
            val angle = 2 * PI.toFloat() * t
            val y = 1f - 2f * t
            val r = abs(y)

            output[i * 3] = r * cos(angle)
            output[i * 3 + 1] = y
            output[i * 3 + 2] = r * sin(angle)
        }
    }

    private fun generateBulbShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = i.toFloat() / particleCount
            val theta = 2f * PI.toFloat() * t
            val y = t * 1.5f - 0.75f
            val r = 0.3f + 0.3f * y * y

            output[i * 3] = r * cos(theta)
            output[i * 3 + 1] = y
            output[i * 3 + 2] = r * sin(theta)
        }
    }

    private fun generateDNAShape(output: FloatArray) {
        val height = 1.5f
        for (i in 0 until particleCount / 2) {
            val t = i.toFloat() / (particleCount / 2)
            val angle = 10f * PI.toFloat() * t

            val radius = 0.2f
            val y = height * (t - 0.5f)

            // Strand 1
            output[i * 6] = radius * cos(angle)
            output[i * 6 + 1] = y
            output[i * 6 + 2] = radius * sin(angle)

            // Strand 2
            output[i * 6 + 3] = -radius * cos(angle)
            output[i * 6 + 4] = y
            output[i * 6 + 5] = -radius * sin(angle)
        }
    }

    private fun generateTwistedTorusShape(output: FloatArray) {
        val majorRadius = 0.5f
        val minorRadius = 0.15f
        val twistFactor = 4f

        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 2f * PI.toFloat()
            val phi = t * twistFactor

            val x = (majorRadius + minorRadius * cos(phi)) * cos(t)
            val y = (majorRadius + minorRadius * cos(phi)) * sin(t)
            val z = minorRadius * sin(phi)

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    private fun generateConeShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = Random.nextFloat()
            val angle = Random.nextFloat() * 2 * PI.toFloat()
            val radius = (1 - t) * 1f

            output[i * 3] = radius * cos(angle)
            output[i * 3 + 1] = t * 2f - 1f
            output[i * 3 + 2] = radius * sin(angle)
        }
    }

    private fun generateCylinderShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * 2 * PI.toFloat()
            val y = Random.nextFloat() * 2f - 1f
            val r = 1f

            output[i * 3] = r * cos(angle)
            output[i * 3 + 1] = y
            output[i * 3 + 2] = r * sin(angle)
        }
    }

    private fun generateInfinityShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 2f * PI.toFloat()
            val a = 0.6f
            val b = 0.4f

            output[i * 3] = a * sin(t)
            output[i * 3 + 1] = b * sin(t) * cos(t)
            output[i * 3 + 2] = 0f
        }
    }

    private fun generateSineWaveShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * 4f * PI.toFloat()
            output[i * 3] = t / PI.toFloat() - 2f
            output[i * 3 + 1] = sin(t)
            output[i * 3 + 2] = 0f
        }
    }

    private fun generateSphereShape(output: FloatArray = positions) {
        for (i in 0 until particleCount) {
            val phi = acos(2 * Random.nextFloat() - 1)
            val theta = 2 * PI.toFloat() * Random.nextFloat()
            val r = 1.0f + Random.nextFloat() * 0.2f // Giảm từ 1.2f xuống 1.0f

            output[i * 3] = r * sin(phi) * cos(theta)
            output[i * 3 + 1] = r * sin(phi) * sin(theta)
            output[i * 3 + 2] = r * cos(phi)
        }
    }

    private fun generateTorusShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val u = Random.nextFloat() * PI.toFloat() * 2
            val v = Random.nextFloat() * PI.toFloat() * 2
            val R = 1.0f // Giảm từ 1.2f xuống 1.0f
            val r = 0.4f // Giảm từ 0.5f xuống 0.4f

            output[i * 3] = (R + r * cos(v)) * cos(u)
            output[i * 3 + 1] = (R + r * cos(v)) * sin(u)
            output[i * 3 + 2] = r * sin(v)
        }
    }

    private fun generateHelixShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val t = (i.toFloat() / particleCount) * PI.toFloat() * 6
            val r = 0.6f // Giảm từ 0.8f xuống 0.6f

            output[i * 3] = r * cos(t)
            output[i * 3 + 1] = (i.toFloat() / particleCount - 0.5f) * 2.5f // Giảm từ 3f xuống 2.5f
            output[i * 3 + 2] = r * sin(t)
        }
    }

    private fun generateCubeShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val size = 1.0f // Giảm từ 1.2f xuống 1.0f
            val face = Random.nextInt(6)
            val u = (Random.nextFloat() - 0.5f) * size * 2
            val v = (Random.nextFloat() - 0.5f) * size * 2

            when (face) {
                0 -> {
                    output[i * 3] = size; output[i * 3 + 1] = u; output[i * 3 + 2] = v
                }

                1 -> {
                    output[i * 3] = -size; output[i * 3 + 1] = u; output[i * 3 + 2] = v
                }

                2 -> {
                    output[i * 3] = u; output[i * 3 + 1] = size; output[i * 3 + 2] = v
                }

                3 -> {
                    output[i * 3] = u; output[i * 3 + 1] = -size; output[i * 3 + 2] = v
                }

                4 -> {
                    output[i * 3] = u; output[i * 3 + 1] = v; output[i * 3 + 2] = size
                }

                5 -> {
                    output[i * 3] = u; output[i * 3 + 1] = v; output[i * 3 + 2] = -size
                }
            }
        }
    }

    private fun generateGalaxyShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val angle = Random.nextFloat() * PI.toFloat() * 2
            val radius = Random.nextFloat() * 1.5f
            val armOffset = Random.nextInt(3) * PI.toFloat() * 2 / 3
            val spiralAngle = angle + radius * 0.5f + armOffset

            output[i * 3] = radius * cos(spiralAngle)
            output[i * 3 + 1] = (Random.nextFloat() - 0.5f) * 0.2f
            output[i * 3 + 2] = radius * sin(spiralAngle)
        }
    }

    private fun generateHeartShape(output: FloatArray) {
        for (i in 0 until particleCount) {
            val v = (Random.nextFloat() * 2f - 1f) * PI.toFloat() // Từ -π đến π
            val u = Random.nextFloat() * 2f * PI.toFloat()
            val scale = 0.06f

            val x = scale * 16 * sin(v).pow(3)
            val y = scale * (13 * cos(v) - 5 * cos(2 * v) - 2 * cos(3 * v) - cos(4 * v))
            val z = sin(u) * (1 + cos(v)) * 0.25f

            output[i * 3] = x
            output[i * 3 + 1] = y
            output[i * 3 + 2] = z
        }
    }

    fun generateTextShape(output: FloatArray, text: String, maxParticles: Int = particleCount) {
        val bitmapSize = 1024
        val textSize = 220f // Kích thước vừa phải, không quá lớn
        val bitmap = Bitmap.createBitmap(bitmapSize, bitmapSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            this.textSize = textSize
            style = Paint.Style.FILL
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

        // Vẽ chữ chính giữa
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val x = bitmapSize / 2f
        val y = bitmapSize / 2f - bounds.centerY()
        canvas.drawText(text, x, y, paint)

        // Lấy pixel và tạo điểm từ các điểm sáng
        val pixels = IntArray(bitmapSize * bitmapSize)
        bitmap.getPixels(pixels, 0, bitmapSize, 0, 0, bitmapSize, bitmapSize)

        var count = 0
        val step = 2 // Điểm dày hơn
        val scale = 1f // Scale to ra trong không gian 3D

        for (j in 0 until bitmapSize step step) {
            for (i in 0 until bitmapSize step step) {
                val pixel = pixels[j * bitmapSize + i]
                if (Color.alpha(pixel) > 128) {
                    val fx = ((i.toFloat() / bitmapSize) * 2f - 1f) * scale
                    val fy = -((j.toFloat() / bitmapSize) * 2f - 1f) * scale
                    val fz = Random.nextFloat() * 0.1f - 0.05f // Tạo chiều sâu

                    if (count < maxParticles) {
                        output[count * 3] = fx
                        output[count * 3 + 1] = fy
                        output[count * 3 + 2] = fz
                        count++
                    }
                }
            }
        }

        Log.d("TextShape", "Generated $count particles for text '$text'")
    }

    fun addBrushPoint(x: Float, y: Float, z: Float = 0f) {
        isCustomMode = true

        // Tạo màu ngẫu nhiên
        val r = Random.nextFloat()
        val g = Random.nextFloat()
        val b = Random.nextFloat()

        // Lưu điểm vào customShape
        customShape.add(PointF(x, y))  // Nếu đang dùng PointF

        // Tính index trong buffer
        val index = customShape.size - 1
        if (index * 3 + 2 >= positions.size) return

        // Tạo vị trí hơi dao động để hiệu ứng đẹp hơn
        val spread = 0.02f
        positions[index * 3] = x + Random.nextFloat() * spread - spread / 2f
        positions[index * 3 + 1] = y + Random.nextFloat() * spread - spread / 2f
        positions[index * 3 + 2] = z + Random.nextFloat() * spread - spread / 2f

        // Áp dụng màu ngẫu nhiên
        colors[index * 3] = r
        colors[index * 3 + 1] = g
        colors[index * 3 + 2] = b

        setupBuffers()
    }


    fun setDragging(dragging: Boolean) {
        isDragging = dragging
    }

    fun updateRotation(x: Float, y: Float) {
        targetRotationY = x * PI.toFloat()
        targetRotationX = y * PI.toFloat() * 0.5f
    }

    private fun createShaderProgram(vertexShaderCode: String, fragmentShaderCode: String): Int {
        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertexShader)
            GLES20.glAttachShader(it, fragmentShader)
            GLES20.glLinkProgram(it)
        }
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
        }
    }

    private fun hsvToRgb(h: Float, s: Float, v: Float): FloatArray {
        val c = v * s
        val x = c * (1 - abs((h / 60f) % 2 - 1))
        val m = v - c

        val (r, g, b) = when {
            h < 60 -> Triple(c, x, 0f)
            h < 120 -> Triple(x, c, 0f)
            h < 180 -> Triple(0f, c, x)
            h < 240 -> Triple(0f, x, c)
            h < 300 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        return floatArrayOf(r + m, g + m, b + m)
    }

    companion object {
        var isCustomMode = false
        var customShape: MutableList<PointF> = mutableListOf()
    }

    fun generateRevolvedSolidShapeFromCustomPath(radialSegments: Int = 60) {
        val path = customShape
        if (path.size < 2) {
            Log.e("ShapeGen", "Không có đủ điểm để tạo khối")
            return
        }

        val totalParticles = path.size * radialSegments
        particleCount = totalParticles
        positions = FloatArray(totalParticles * 3)
        colors = FloatArray(totalParticles * 3)

        var index = 0
        for (i in 0 until path.size) {
            val p = path[i]

            val y = p.x        // Chiều cao dọc trục Y
            val radius = p.y   // Khoảng cách từ tâm (dùng làm bán kính)

            for (j in 0 until radialSegments) {
                val angle = 2 * PI.toFloat() * j / radialSegments
                val cosA = cos(angle)
                val sinA = sin(angle)

                val x = radius * cosA
                val z = radius * sinA

                positions[index * 3] = x
                positions[index * 3 + 1] = y
                positions[index * 3 + 2] = z

                colors[index * 3] = customColor[0]
                colors[index * 3 + 1] = customColor[1]
                colors[index * 3 + 2] = customColor[2]

                index++
            }
        }

        setupBuffers()
        initialPositions = positions.copyOf()
        targetPositions = positions.copyOf()
    }
    // Nhận danh sách điểm màn hình, convert -> NDC, resample và dựng tube
    fun setStrokeFromScreenPoints(screenPts: List<PointF>, viewW: Int, viewH: Int,
                                  targetSpacing: Float = 0.03f,
                                  radius: Float = 0.06f,
                                  radialSegments: Int = 16) {
        if (screenPts.size < 2) return

        // 1) Màn hình -> NDC
        val ndc = screenPts.map { p ->
            val nx = (p.x / viewW) * 2f - 1f
            val ny = -((p.y / viewH) * 2f - 1f)
            Vector3(nx, ny, 0f)
        }

        // 2) Resample cách đều (đơn giản & ổn định cho particle)
        val uniform = resamplePolyline(ndc, targetSpacing)

        // 3) Lưu stroke và dựng ống
        strokePath.clear()
        strokePath.addAll(uniform)
        isCustomMode = true

        // Màu random mỗi vòng (đẹp mắt)
        generate3DStrokeFromPath(radius = radius, radialSegments = radialSegments)
        setupBuffers()
    }

    // Resample polyline để các điểm cách đều ~spacing
    private fun resamplePolyline(src: List<Vector3>, spacing: Float): List<Vector3> {
        if (src.size < 2) return src
        val out = ArrayList<Vector3>()
        var prev = src[0]
        out.add(prev)
        var acc = 0f
        for (i in 1 until src.size) {
            val cur = src[i]
            var seg = length(Vector3(cur.x - prev.x, cur.y - prev.y, cur.z - prev.z))
            var dir = if (seg > 1e-6f) normalize(Vector3(cur.x - prev.x, cur.y - prev.y, cur.z - prev.z)) else Vector3(0f, 0f, 0f)
            while (acc + seg >= spacing) {
                val t = (spacing - acc) / seg
                val nx = prev.x + dir.x * (spacing - acc)
                val ny = prev.y + dir.y * (spacing - acc)
                val nz = prev.z + dir.z * (spacing - acc)
                val np = Vector3(nx, ny, nz)
                out.add(np)
                prev = np
                seg = length(Vector3(cur.x - prev.x, cur.y - prev.y, cur.z - prev.z))
                dir = if (seg > 1e-6f) normalize(Vector3(cur.x - prev.x, cur.y - prev.y, cur.z - prev.z)) else Vector3(0f, 0f, 0f)
                acc = 0f
            }
            acc += seg
            prev = cur
        }
        if (out.last() != src.last()) out.add(src.last())
        return out
    }

    // (tùy chọn) Xóa stroke hiện tại
    fun clearStroke() {
        strokePath.clear()
        isCustomMode = false
        // quay về hình mặc định
        generateSphereShape(positions)
        initialPositions = positions.copyOf()
        targetPositions = positions.copyOf()
        setupBuffers()
    }

}
