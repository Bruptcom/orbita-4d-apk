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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Motor nativo de Papel de Parede 4D sincronizado com Choreographer (até 120 Hz no Cubot King Kong X 5G).
 * Usa Sensor.TYPE_ROTATION_VECTOR para paralaxe de profundidade suave com estrelas, meteoros e faíscas.
 */
class Orbita4DWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OrbitaEngine()

    private inner class OrbitaEngine : Engine(), SensorEventListener, Choreographer.FrameCallback {
        private val choreographer = Choreographer.getInstance()
        private val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        private val rotationSensor: Sensor? =
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        private val bgBitmap: Bitmap = BitmapFactory.decodeResource(resources, R.drawable.wallpaper_bg)
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val meteorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 236, 255)
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3f
        }
        private val emberPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        private var widthPx = 1080
        private var heightPx = 2408
        private var visible = false
        private var lastFrameNs = 0L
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


        private val stars = Array(180) { i ->
            val depth = if (i < 95) 0.25f + Random.nextFloat() * 0.25f
                        else if (i < 150) 0.55f + Random.nextFloat() * 0.3f
                        else 0.9f + Random.nextFloat() * 0.55f
            val tint = when (i % 5) {
                0 -> Color.rgb(219, 234, 254)
                1 -> Color.rgb(254, 243, 199)
                else -> Color.WHITE
            }
            Star(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                depth = depth,
                size = 1.4f + depth * Random.nextFloat() * 3.1f,
                phase = Random.nextFloat() * 6.28f,
                color = tint,
                speed = 0.004f + depth * 0.009f
            )
        }

        private val embers = Array(36) {
            Ember(
                progress = Random.nextFloat(),
                driftX = (Random.nextFloat() - 0.5f) * 0.28f,
                size = 2.2f + Random.nextFloat() * 4.2f,
                speed = 0.14f + Random.nextFloat() * 0.16f
            )
        }

        private var meteorCooldown = 2.2f
        private var meteorLife = 0f
        private var meteorX = 0f
        private var meteorY = 0f

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            widthPx = width
            heightPx = height
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                rotationSensor?.let {
                    sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
                lastFrameNs = System.nanoTime()
                choreographer.postFrameCallback(this)
            } else {
                sensorManager.unregisterListener(this)
                choreographer.removeFrameCallback(this)
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float, yOffset: Float,
            xOffsetStep: Float, yOffsetStep: Float,
            xPixelOffset: Int, yPixelOffset: Int
        ) {
            launcherOffsetX = xOffset
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val pitch = orientation[1]
                val roll = orientation[2]
                if (basePitch == null || baseRoll == null) {
                    basePitch = pitch
                    baseRoll = roll
                }
                targetTiltX = (((roll - (baseRoll ?: 0f)) * 2.1f).coerceIn(-1f, 1f))
                targetTiltY = (((pitch - (basePitch ?: 0f)) * 1.9f).coerceIn(-1f, 1f))
            } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                targetTiltX = ((-event.values[0] / 5.5f).coerceIn(-1f, 1f))
                targetTiltY = (((event.values[1] - 4.5f) / 6.0f).coerceIn(-1f, 1f))
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible) return
            val dt = ((frameTimeNanos - lastFrameNs).coerceIn(1_000_000L, 50_000_000L)) / 1_000_000_000f
            lastFrameNs = frameTimeNanos
            elapsedSec += dt

            val homeShift = (launcherOffsetX - 0.5f) * 0.45f
            val autoX = sin(elapsedSec * 0.42f) * 0.14f
            val autoY = cos(elapsedSec * 0.31f) * 0.08f
            val desiredX = (targetTiltX + homeShift + autoX).coerceIn(-1.2f, 1.2f)
            val desiredY = (targetTiltY + autoY).coerceIn(-1.1f, 1.1f)

            val lerp = (dt * 4.2f).coerceIn(0f, 1f)
            tiltX += (desiredX - tiltX) * lerp
            tiltY += (desiredY - tiltY) * lerp

            drawScene(dt)
            choreographer.postFrameCallback(this)
        }

        private fun drawScene(dt: Float) {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockHardwareCanvas() ?: holder.lockCanvas()
                if (canvas == null) return

                canvas.drawColor(Color.parseColor("#04060B"))

                // 1. Background artwork with overscan parallax
                val overscan = 1.12f
                val imgRatio = bgBitmap.width.toFloat() / bgBitmap.height.toFloat()
                val viewRatio = widthPx.toFloat() / heightPx.toFloat()
                val drawW: Float
                val drawH: Float
                if (viewRatio > imgRatio) {
                    drawW = widthPx * overscan
                    drawH = drawW / imgRatio
                } else {
                    drawH = heightPx * overscan
                    drawW = drawH * imgRatio
                }
                val shiftX = -tiltX * (widthPx * 0.036f)
                val shiftY = -tiltY * (heightPx * 0.025f)
                val left = (widthPx - drawW) * 0.5f + shiftX
                val top = (heightPx - drawH) * 0.5f + shiftY
                val dst = RectF(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(bgBitmap, null, dst, bgPaint)

                // 2. Multi-layer 3D moving twinkling stars
                for (star in stars) {
                    star.x = (star.x + star.speed * dt) % 1f
                    star.y = (star.y + star.speed * 0.35f * dt) % 1f
                    val px = star.x * widthPx + tiltX * widthPx * 0.08f * star.depth
                    val py = star.y * heightPx + tiltY * heightPx * 0.06f * star.depth
                    val twinkle = 0.45f + 0.55f * sin(elapsedSec * (1.8f + star.depth * 2f) + star.phase)
                    starPaint.color = star.color
                    starPaint.alpha = (twinkle * 235).toInt().coerceIn(20, 255)
                    canvas.drawCircle(px, py, star.size, starPaint)
                }

                // 3. Drifting amber embers from wrecked ship core
                val originX = widthPx * 0.50f + tiltX * widthPx * 0.02f
                val originY = heightPx * 0.48f + tiltY * heightPx * 0.015f
                for (e in embers) {
                    e.progress = (e.progress + e.speed * dt) % 1f
                    val p = e.progress
                    val ex = originX + e.driftX * widthPx * (0.4f + p * 1.4f) + sin(p * 6f + elapsedSec) * 18f
                    val ey = originY - p * heightPx * 0.24f
                    val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f) * 220f
                    emberPaint.color = Color.rgb(251, 168, 48)
                    emberPaint.alpha = alpha.toInt()
                    canvas.drawCircle(ex, ey, e.size * (1f - p * 0.45f), emberPaint)
                }

                // 4. Shooting meteor streaks
                if (meteorCooldown > 0f) {
                    meteorCooldown -= dt
                    if (meteorCooldown <= 0f) {
                        meteorX = widthPx * (0.25f + Random.nextFloat() * 0.72f)
                        meteorY = heightPx * (0.04f + Random.nextFloat() * 0.28f)
                        meteorLife = 0.72f
                    }
                } else {
                    meteorLife -= dt
                    if (meteorLife <= 0f) {
                        meteorCooldown = 3.5f + Random.nextFloat() * 5.0f
                    } else {
                        meteorX -= 760f * dt
                        meteorY += 380f * dt
                        val alpha = sin((meteorLife / 0.72f) * PI.toFloat()).coerceIn(0f, 1f) * 210f
                        meteorPaint.alpha = alpha.toInt()
                        canvas.drawLine(meteorX, meteorY, meteorX + 125f, meteorY - 62f, meteorPaint)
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
