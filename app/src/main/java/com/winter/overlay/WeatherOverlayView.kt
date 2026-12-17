package com.winter.overlay

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

class WeatherOverlayView(context: Context) : View(context) {

    private class Particle(
        var type: Int,
        var x: Float,
        var y: Float,
        var vy: Float,
        var vx: Float,
        var size: Float,
        var phase: Float,
        var alpha: Float
    )

    private val particles = ArrayList<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val shelfBins = 36
    private val bottomSnow = FloatArray(shelfBins)
    private var iceLevel = 0f

    private var wind = 12f
    private var targetWind = 12f
    private var lastNs = System.nanoTime()
    private var timeSec = 0f

    private val bulbColors = intArrayOf(
        Color.parseColor("#EF4444"),
        Color.parseColor("#FACC15"),
        Color.parseColor("#22C55E"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#F472B6")
    )

    private fun spawn(type: Int, randomY: Boolean): Particle {
        val w = if (width > 0) width.toFloat() else 1080f
        val h = if (height > 0) height.toFloat() else 2200f
        return if (type == 0) {
            val layer = Random.nextFloat()
            Particle(
                type = 0,
                x = Random.nextFloat() * (w + 120f) - 60f,
                y = if (randomY) Random.nextFloat() * h else -20f - Random.nextFloat() * 40f,
                vy = 60f + layer * 145f,
                vx = (Random.nextFloat() - 0.5f) * 30f,
                size = 3f + layer * 7.5f,
                phase = Random.nextFloat() * 6.28f,
                alpha = 0.45f + layer * 0.5f
            )
        } else {
            Particle(
                type = 1,
                x = Random.nextFloat() * (w + 160f) - 80f,
                y = if (randomY) Random.nextFloat() * h else -40f - Random.nextFloat() * 60f,
                vy = 850f + Random.nextFloat() * 480f,
                vx = 75f + Random.nextFloat() * 55f,
                size = 24f + Random.nextFloat() * 28f,
                phase = 0f,
                alpha = 0.35f + Random.nextFloat() * 0.42f
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
        lastNs = now
        timeSec += dt

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) {
            postInvalidateOnAnimation()
            return
        }

        if (Random.nextFloat() < dt * 0.35f) {
            targetWind = (Random.nextFloat() - 0.45f) * 75f
        }
        wind += (targetWind - wind) * dt * 0.8f

        val snowCount = if (OverlayState.snowEnabled) (12 + OverlayState.snowIntensity * 1.9f).toInt() else 0
        val rainCount = if (OverlayState.rainEnabled) (16 + OverlayState.rainIntensity * 2.0f).toInt() else 0
        val sleetCount = if (OverlayState.sleetEnabled) (18 + OverlayState.sleetIntensity * 1.9f).toInt() else 0
        val total = snowCount + rainCount + sleetCount

        while (particles.size < total) {
            val r = Random.nextInt(total.coerceAtLeast(1))
            val type = when {
                r < snowCount -> 0
                r < snowCount + rainCount -> 1
                else -> if (Random.nextBoolean()) 0 else 1
            }
            particles.add(spawn(type, particles.size < 30))
        }
        if (particles.size > total) {
            particles.subList(total, particles.size).clear()
        }

        val accumulate = (OverlayState.snowEnabled && OverlayState.snowAccumulate) || OverlayState.sleetEnabled
        val frozenSnow = (OverlayState.snowEnabled && OverlayState.snowFreeze) || (OverlayState.sleetEnabled && OverlayState.sleetFreeze)
        val frozenRain = (OverlayState.rainEnabled && OverlayState.rainFreeze) || (OverlayState.sleetEnabled && OverlayState.sleetFreeze)

        if (OverlayState.toysEnabled) {
            drawGarland(canvas, w)
        }

        if ((frozenSnow || frozenRain) && total > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 18f
            paint.color = Color.argb(65, 186, 230, 253)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.style = Paint.Style.FILL
        }

        for (i in particles.indices) {
            val p = particles[i]
            if (p.type == 0) {
                p.phase += dt * 1.8f
                p.x += (p.vx + wind + sin(p.phase) * 28f) * dt
                p.y += p.vy * dt

                if (p.y > h - 10f) {
                    if (accumulate) {
                        val b = ((p.x / w) * shelfBins).toInt().coerceIn(0, shelfBins - 1)
                        bottomSnow[b] = (bottomSnow[b] + 2.2f).coerceAtMost(48f)
                        if (b > 0) bottomSnow[b - 1] = (bottomSnow[b - 1] + 0.9f).coerceAtMost(48f)
                        if (b < shelfBins - 1) bottomSnow[b + 1] = (bottomSnow[b + 1] + 0.9f).coerceAtMost(48f)
                    }
                    particles[i] = spawn(0, false)
                    continue
                }
                if (p.x < -60f) p.x = w + 40f
                if (p.x > w + 60f) p.x = -40f

                val fade = if (p.y > h - 140f) ((h - p.y) / 140f).coerceIn(0f, 1f) else 1f
                paint.color = Color.argb((p.alpha * fade * 255).toInt(), 248, 250, 252)
                canvas.drawCircle(p.x, p.y, p.size, paint)
            } else {
                p.x += (p.vx + wind * 1.6f) * dt
                p.y += p.vy * dt
                if (p.y > h + 30f) {
                    if (frozenRain) iceLevel = (iceLevel + 0.008f).coerceAtMost(1f)
                    particles[i] = spawn(1, false)
                    continue
                }
                if (p.x < -80f) p.x = w + 60f
                if (p.x > w + 80f) p.x = -60f

                linePaint.strokeWidth = 2.6f
                linePaint.color = Color.argb((p.alpha * 255).toInt(), 186, 230, 253)
                val dx = (p.vx + wind * 1.6f) * 0.03f
                canvas.drawLine(p.x, p.y, p.x - dx, p.y - p.size, linePaint)
            }
        }

        if (!frozenSnow) {
            for (b in 0 until shelfBins) {
                bottomSnow[b] = (bottomSnow[b] - dt * 2.1f).coerceAtLeast(0f)
            }
        }
        if (!frozenRain) {
            iceLevel = (iceLevel - dt * 0.06f).coerceAtLeast(0f)
        }

        var maxSnow = 0f
        for (v in bottomSnow) if (v > maxSnow) maxSnow = v
        if (maxSnow > 1f) {
            val path = Path()
            path.moveTo(0f, h)
            val step = w / (shelfBins - 1)
            for (b in 0 until shelfBins) {
                path.lineTo(b * step, h - bottomSnow[b])
            }
            path.lineTo(w, h)
            path.close()
            paint.style = Paint.Style.FILL
            paint.color = if (frozenSnow) Color.argb(225, 186, 230, 253) else Color.argb(235, 248, 250, 252)
            canvas.drawPath(path, paint)
        }

        if (iceLevel > 0.15f) {
            paint.color = Color.argb((120 + iceLevel * 100).toInt(), 186, 230, 253)
            val count = 16
            val step = w / count
            for (k in 0 until count) {
                val ix = k * step + step * 0.5f
                val ih = (16f + (k % 3) * 14f) * iceLevel
                val pth = Path().apply {
                    moveTo(ix - 8f, 0f)
                    lineTo(ix + 8f, 0f)
                    lineTo(ix, ih)
                    close()
                }
                canvas.drawPath(pth, paint)
            }
        }

        postInvalidateOnAnimation()
    }

    private fun drawGarland(canvas: Canvas, w: Float) {
        val wire = Path()
        wire.moveTo(0f, 18f)
        wire.quadTo(w * 0.25f, 92f, w * 0.5f, 34f)
        wire.quadTo(w * 0.75f, 96f, w, 18f)
        linePaint.strokeWidth = 5f
        linePaint.color = Color.parseColor("#1E293B")
        linePaint.style = Paint.Style.STROKE
        canvas.drawPath(wire, linePaint)
        linePaint.style = Paint.Style.FILL

        val bulbs = 10
        for (i in 0 until bulbs) {
            val t = (i + 0.5f) / bulbs
            val bx = w * t
            val by = 32f + kotlin.math.abs(sin(t * Math.PI * 2)).toFloat() * 44f
            val twinkle = 0.55f + 0.45f * sin(timeSec * 3.2f + i * 0.9f)
            val baseCol = bulbColors[i % bulbColors.size]
            paint.color = Color.argb((twinkle * 110).toInt(), Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            canvas.drawCircle(bx, by, 22f, paint)
            paint.color = Color.argb((twinkle * 255).toInt(), Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            canvas.drawCircle(bx, by, 10f, paint)
        }
    }
}
