package com.orbita4d.livewallpaper

import android.content.Context
import android.graphics.*
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import java.io.File
import kotlin.math.*
import kotlin.random.Random

class Orbita4DWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = Orbita4DEngine()

    inner class Orbita4DEngine : Engine(), SensorEventListener, Choreographer.FrameCallback {

        private val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        private val rotationSensor: Sensor? =
            sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        private val accelSensor: Sensor? =
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        private val choreographer = Choreographer.getInstance()
        private var visible = false
        private var widthPx = 0
        private var heightPx = 0
        private var lastFrameNanos = 0L
        private var elapsedSec = 0f

        private var targetTiltX = 0f
        private var targetTiltY = 0f
        private var tiltX = 0f
        private var tiltY = 0f
        private var launcherOffsetX = 0.5f

        private val rotationMatrix = FloatArray(9)
        private val orientation = FloatArray(3)
        private var basePitch: Float? = null
        private var baseRoll: Float? = null

        private var bgBitmap: Bitmap? = null
        private var lastCustomTimestamp = -1L

        private val camera = Camera()
        private val matrix3D = Matrix()

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val nebulaPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val emberPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val meteorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }

        private val stars = Array(240) { i ->
            val depth = when {
                i < 110 -> 0.35f + Random.nextFloat() * 0.3f
                i < 185 -> 0.85f + Random.nextFloat() * 0.45f
                else -> 1.55f + Random.nextFloat() * 0.85f
            }
            val tint = when (i % 5) {
                0 -> Color.rgb(186, 230, 253)
                1 -> Color.rgb(253, 224, 71)
                2 -> Color.rgb(216, 180, 254)
                else -> Color.WHITE
            }
            Star(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                depth = depth,
                size = 1.6f + depth * 2.4f,
                phase = Random.nextFloat() * 6.28f,
                color = tint,
                speed = 0.008f + depth * 0.022f
            )
        }

        private val embers = Array(45) {
            Ember(
                progress = Random.nextFloat(),
                driftX = (Random.nextFloat() - 0.5f) * 0.35f,
                size = 2.5f + Random.nextFloat() * 4.5f,
                speed = 0.08f + Random.nextFloat() * 0.14f
            )
        }

        private var meteorCooldown = 1.2f
        private var meteorLife = 0f
        private var meteorX = 0f
        private var meteorY = 0f

        private fun ensureBitmapLoaded() {
            val prefs = getSharedPreferences("orbita_prefs", Context.MODE_PRIVATE)
            val useCustom = prefs.getBoolean("use_custom", false)
            val customFile = File(filesDir, "custom_bg.jpg")

            if (useCustom && customFile.exists()) {
                val mod = customFile.lastModified()
                if (bgBitmap == null || mod != lastCustomTimestamp) {
                    bgBitmap = BitmapFactory.decodeFile(customFile.absolutePath)
                    lastCustomTimestamp = mod
                }
            } else if (bgBitmap == null || lastCustomTimestamp != 0L) {
                bgBitmap = BitmapFactory.decodeResource(resources, R.drawable.wallpaper_bg)
                lastCustomTimestamp = 0L
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                basePitch = null
                baseRoll = null
                ensureBitmapLoaded()
                rotationSensor?.let {
                    sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                } ?: accelSensor?.let {
                    sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
                lastFrameNanos = System.nanoTime()
                choreographer.postFrameCallback(this)
            } else {
                sensorManager.unregisterListener(this)
                choreographer.removeFrameCallback(this)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            widthPx = width
            heightPx = height
            ensureBitmapLoaded()
        }

        override fun onOffsetsChanged(
            xOffset: Float, yOffset: Float,
            xOffsetStep: Float, yOffsetStep: Float,
            xPixelOffset: Int, yPixelOffset: Int
        ) {
            launcherOffsetX = xOffset
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR ||
                event.sensor.type == Sensor.TYPE_ROTATION_VECTOR
            ) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val pitch = orientation[1]
                val roll = orientation[2]

                if (basePitch == null) {
                    basePitch = pitch
                    baseRoll = roll
                }
                basePitch = basePitch!! + (pitch - basePitch!!) * 0.015f
                baseRoll = baseRoll!! + (roll - baseRoll!!) * 0.015f

                // Alta sensibilidade estilo Pixel 4D
                targetTiltX = ((roll - baseRoll!!) * 3.2f).coerceIn(-1.4f, 1.4f)
                targetTiltY = ((pitch - basePitch!!) * 3.2f).coerceIn(-1.4f, 1.4f)
            } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                targetTiltX = (-event.values[0] / 4.2f).coerceIn(-1.4f, 1.4f)
                targetTiltY = ((event.values[1] - 5.5f) / 4.2f).coerceIn(-1.4f, 1.4f)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible) return
            val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = frameTimeNanos
            elapsedSec += dt

            // Interpolação rápida e fluida
            tiltX += (targetTiltX - tiltX) * 0.16f
            tiltY += (targetTiltY - tiltY) * 0.16f

            drawScene(dt)
            choreographer.postFrameCallback(this)
        }

        private fun drawScene(dt: Float) {
            if (widthPx <= 0 || heightPx <= 0) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                canvas.drawColor(Color.parseColor("#03050A"))

                val prefs = getSharedPreferences("orbita_prefs", Context.MODE_PRIVATE)
                val isRear = prefs.getBoolean("rear_screen", false)

                val pageShift = (launcherOffsetX - 0.5f) * 95f
                val totalShiftX = tiltX * 145f - pageShift
                val totalShiftY = tiltY * 145f

                // 1. Plano de Fundo com Inclinação 3D real + Zoom Dinâmico (Estilo Pixel 4D)
                bgBitmap?.let { bmp ->
                    val baseScale = max(
                        widthPx.toFloat() / bmp.width,
                        heightPx.toFloat() / bmp.height
                    ) * if (isRear) 1.22f else 1.32f

                    val pulseZoom = 1f + sin(elapsedSec * 0.9f) * 0.025f + (abs(tiltX) + abs(tiltY)) * 0.03f
                    val scale = baseScale * pulseZoom

                    canvas.save()
                    canvas.translate(widthPx * 0.5f + totalShiftX, heightPx * 0.5f + totalShiftY)

                    camera.save()
                    camera.rotateY(tiltX * 11f)
                    camera.rotateX(-tiltY * 11f)
                    camera.getMatrix(matrix3D)
                    camera.restore()

                    canvas.concat(matrix3D)
                    canvas.scale(scale, scale)
                    canvas.drawBitmap(bmp, -bmp.width * 0.5f, -bmp.height * 0.5f, bgPaint)
                    canvas.restore()
                }

                // 2. Brilho Nebulosa Atmosférica (camada intermediária)
                nebulaPaint.shader = RadialGradient(
                    widthPx * 0.5f + totalShiftX * 1.4f,
                    heightPx * 0.45f + totalShiftY * 1.4f,
                    max(widthPx, heightPx) * 0.65f,
                    intArrayOf(
                        Color.argb(48, 245, 158, 11),
                        Color.argb(28, 56, 189, 248),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), nebulaPaint)

                // 3. Estrelas em 3 Camadas de Profundidade (Paralaxe Intensa)
                for (s in stars) {
                    s.y -= s.speed * dt
                    if (s.y < -0.05f) {
                        s.y = 1.05f
                        s.x = Random.nextFloat()
                    }
                    val sx = ((s.x * widthPx + totalShiftX * s.depth * 1.65f) % widthPx + widthPx) % widthPx
                    val sy = ((s.y * heightPx + totalShiftY * s.depth * 1.65f) % heightPx + heightPx) % heightPx
                    val twinkle = 0.5f + 0.5f * sin(elapsedSec * 3.5f + s.phase)

                    starPaint.color = s.color
                    starPaint.alpha = (110 + twinkle * 145).toInt().coerceIn(0, 255)
                    canvas.drawCircle(sx, sy, s.size * (0.85f + twinkle * 0.35f), starPaint)
                }

                // 4. Faíscas/Poeira Cósmica em Primeiro Plano (Movimento Opsto/Rápido)
                for (e in embers) {
                    e.progress += e.speed * dt
                    if (e.progress > 1f) e.progress -= 1f
                    val p = e.progress
                    val ex = widthPx * (0.5f + e.driftX * p * 2.2f) + totalShiftX * 2.3f
                    val ey = heightPx * (0.85f - p * 0.75f) + totalShiftY * 2.3f
                    val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f) * 210f

                    emberPaint.color = Color.rgb(251, 191, 36)
                    emberPaint.alpha = alpha.toInt()
                    canvas.drawCircle(ex, ey, e.size * (1f - p * 0.35f), emberPaint)
                }

                // 5. Meteoros Cruzando o Espaço
                if (meteorCooldown > 0f) {
                    meteorCooldown -= dt
                    if (meteorCooldown <= 0f) {
                        meteorX = widthPx * (0.2f + Random.nextFloat() * 0.75f)
                        meteorY = heightPx * (0.05f + Random.nextFloat() * 0.3f)
                        meteorLife = 0.65f
                    }
                } else {
                    meteorLife -= dt
                    if (meteorLife <= 0f) {
                        meteorCooldown = 2.2f + Random.nextFloat() * 3.5f
                    } else {
                        meteorX -= 920f * dt
                        meteorY += 460f * dt
                        val alpha = sin((meteorLife / 0.65f) * PI.toFloat()).coerceIn(0f, 1f) * 230f
                        meteorPaint.alpha = alpha.toInt()
                        canvas.drawLine(meteorX, meteorY, meteorX + 150f, meteorY - 75f, meteorPaint)
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }

        override fun onDestroy() {
            visible = false
            sensorManager.unregisterListener(this)
            choreographer.removeFrameCallback(this)
            super.onDestroy()
        }
    }
}

private data class Star(
    var x: Float, var y: Float, val depth: Float,
    val size: Float, val phase: Float, val color: Int, val speed: Float
)

private data class Ember(
    var progress: Float, val driftX: Float, val size: Float, val speed: Float
)
