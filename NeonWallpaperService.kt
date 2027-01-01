package com.example.neontilt

import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.MotionEvent
import android.graphics.*
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlin.math.*

class NeonWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = NeonEngine()

    inner class NeonEngine : Engine(), SensorEventListener {
        private val handler = Handler(Looper.getMainLooper())
        private val sensors = getSystemService(SENSOR_SERVICE) as SensorManager
        private val accel = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        private val frameDelegate = lazy(LazyThreadSafetyMode.NONE) {
            (0..8).map { index ->
                assets.open("pose_$index.jpg").use { input ->
                    BitmapFactory.decodeStream(input) ?: error("Unable to decode pose_$index.jpg")
                }
            }
        }
        private val frames by frameDelegate
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private var visible = false
        private var sw = 1
        private var sh = 1
        private var tiltX = 0f
        private var tiltY = 0f
        private var previousMagnitude = 0f
        private var fallStarted = 0L
        private var lastFall = 0L
        private var shotAt = 0L
        private var crackAt = 0L
        private var hitX = .5f
        private var hitY = .46f
        private var lastTap = 0L
        private var surfaceReady = false
        private var sensorRegistered = false

        private val ticker = object : Runnable {
            override fun run() {
                render()
                if (visible) handler.postDelayed(this, 33L)
            }
        }

        init { setTouchEventsEnabled(true) }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            sw = width.coerceAtLeast(1); sh = height.coerceAtLeast(1)
            surfaceReady = true
            if (visible) startRendering()
            render()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            stopRendering()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (v && surfaceReady) startRendering() else stopRendering()
        }

        private fun startRendering() {
            handler.removeCallbacks(ticker)
            if (!sensorRegistered && accel != null) {
                sensorRegistered = sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            }
            handler.post(ticker)
        }

        private fun stopRendering() {
            handler.removeCallbacks(ticker)
            if (sensorRegistered) {
                sensors.unregisterListener(this)
                sensorRegistered = false
            }
        }

        override fun onDestroy() {
            visible = false
            surfaceReady = false
            stopRendering()
            if (frameDelegate.isInitialized()) frames.forEach { if (!it.isRecycled) it.recycle() }
            super.onDestroy()
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastTap > 220L) {
                    lastTap = now
                    shotAt = now
                    crackAt = now
                    hitX = (event.x / sw).coerceIn(.16f, .84f)
                    hitY = (event.y / sh).coerceIn(.16f, .82f)
                }
                render()
            }
            super.onTouchEvent(event)
        }

        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0] / SensorManager.GRAVITY_EARTH
            val y = event.values[1] / SensorManager.GRAVITY_EARTH
            tiltX = tiltX * .84f + x * .16f
            tiltY = tiltY * .84f + y * .16f
            // Use lateral acceleration only: gravity on the portrait Y axis must not
            // trigger a fall as soon as the wallpaper starts on a normally held phone.
            val magnitude = abs(tiltX)
            val now = SystemClock.elapsedRealtime()
            if (magnitude > .62f && previousMagnitude < .48f && now - lastFall > 4200L) {
                fallStarted = now
                lastFall = now
            }
            previousMagnitude = magnitude
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        private fun ease(v: Float): Float {
            val t = v.coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        private fun render() {
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas() ?: return
                val now = SystemClock.elapsedRealtime()
                c.drawColor(Color.rgb(5, 7, 13))

                val fallAge = if (fallStarted == 0L) Long.MAX_VALUE else now - fallStarted
                val falling = fallAge in 0L..1250L
                val recovering = fallAge in 1251L..3000L
                if (fallAge > 3000L) fallStarted = 0L

                val shotAge = now - shotAt
                val firing = shotAt != 0L && shotAge in 0L..850L
                val crackAge = now - crackAt

                // Keep idle poses calm; reserve aim/fire poses for an actual tap.
                val idleBeat = (now % 4200L).toInt()
                val frameIndex = when {
                    falling -> if (fallAge < 620L) 0 else 1
                    recovering -> if (fallAge < 2050L) 7 else 8
                    firing -> when {
                        shotAge < 170L -> 4
                        shotAge < 430L -> 5
                        else -> 6
                    }
                    idleBeat < 950 -> 2
                    idleBeat < 1900 -> 3
                    else -> 8
                }
                val bitmap = frames[frameIndex]
                val fit = max(sw.toFloat() / bitmap.width, sh.toFloat() / bitmap.height)
                val px = (tiltX * sw * .025f).coerceIn(-sw * .045f, sw * .045f)
                val py = (-tiltY * sh * .022f).coerceIn(-sh * .04f, sh * .04f)
                var dx = px
                var dy = py
                var rotation = tiltX * 1.5f
                var scale = fit * (1f + sin(now / 950f) * .004f)
                val direction = -tiltX.sign().let { if (it == 0f) 1f else it }
                if (falling) {
                    val e = ease(fallAge / 1250f)
                    dx += direction * sw * .14f * e
                    dy += sh * .09f * e
                    rotation += direction * 20f * e
                    scale *= 1.045f
                } else if (recovering) {
                    val e = ease((fallAge - 1250L) / 1750f)
                    dx += direction * sw * .14f * (1f - e)
                    dy += sh * .09f * (1f - e)
                    rotation += direction * 20f * (1f - e)
                    scale *= 1.045f - .045f * e
                }

                c.save()
                c.translate(sw / 2f + dx, sh / 2f + dy)
                c.rotate(rotation)
                c.scale(scale, scale)
                c.drawBitmap(bitmap, null, RectF(-bitmap.width / 2f, -bitmap.height / 2f,
                    bitmap.width / 2f, bitmap.height / 2f), paint)
                c.restore()

                drawAtmosphere(c, now, px, py)
                if (firing) {
                    val flash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        alpha = ((1f - shotAge / 850f).coerceIn(0f, 1f) * 50).toInt()
                    }
                    c.drawRect(0f, 0f, sw.toFloat(), sh.toFloat(), flash)
                }
                if (crackAge in 0L..9000L) {
                    val fade = if (crackAge < 6500L) 1f else (1f - (crackAge - 6500L) / 2500f).coerceIn(0f, 1f)
                    drawCrackedGlass(c, hitX * sw, hitY * sh, fade)
                }
            } catch (_: RuntimeException) {
                // Surface recreation can race a frame; the next tick retries safely.
            } finally {
                if (c != null) {
                    try { surfaceHolder.unlockCanvasAndPost(c) } catch (_: RuntimeException) { }
                }
            }
        }

        private fun drawAtmosphere(c: Canvas, now: Long, px: Float, py: Float) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, sh * .55f, 0f, sh.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(32, 255, 35, 20), Color.TRANSPARENT),
                    floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            }
            c.drawRect(0f, sh * .45f, sw.toFloat(), sh.toFloat(), glow)
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 75 }
            for (i in 0 until 15) {
                val x = ((i * 173L + now / 28L) % sw).toFloat() + px * .2f
                val y = ((i * 317L + now / 19L) % sh).toFloat() + py * .2f
                c.drawCircle(x, y, if (i % 3 == 0) 2f else 1f, dot)
            }
        }

        private fun drawCrackedGlass(c: Canvas, x: Float, y: Float, fade: Float) {
            val radius = min(sw, sh) * .34f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                alpha = (195 * fade).toInt()
                style = Paint.Style.STROKE
                strokeWidth = max(1.1f, sw / 520f)
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 20) {
                val a = i * PI * 2.0 / 20.0 + sin(i * 7.1) * .12
                val r1 = radius * (.50f + (i % 5) * .09f)
                val r2 = radius * (.76f + (i % 4) * .055f)
                val x1 = x + cos(a).toFloat() * r1
                val y1 = y + sin(a).toFloat() * r1
                val path = Path().apply {
                    moveTo(x, y); lineTo(x1, y1)
                    lineTo(x + cos(a + .035).toFloat() * r2, y + sin(a + .035).toFloat() * r2)
                }
                c.drawPath(path, p)
                if (i % 2 == 0) {
                    val branch = Path().apply {
                        moveTo(x1, y1)
                        lineTo(x1 + cos(a + .7).toFloat() * radius * .13f,
                            y1 + sin(a + .7).toFloat() * radius * .13f)
                    }
                    p.strokeWidth = max(1f, sw / 850f)
                    c.drawPath(branch, p)
                    p.strokeWidth = max(1.1f, sw / 520f)
                }
            }
            p.strokeWidth = max(1f, sw / 700f)
            p.alpha = (130 * fade).toInt()
            c.drawCircle(x, y, radius * .105f, p)
            p.style = Paint.Style.FILL
            p.color = Color.BLACK
            p.alpha = (190 * fade).toInt()
            c.drawCircle(x, y, radius * .033f, p)
            p.color = Color.WHITE
            p.alpha = (80 * fade).toInt()
            c.drawCircle(x - radius * .025f, y - radius * .025f, radius * .012f, p)
        }
    }
}
