package com.revc.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * Painted start-screen backdrop: a purple and orange Vice City sunset, sea
 * reflections, a skyline with lit windows and two palm silhouettes. Drawn with
 * plain shapes, so it needs no image files and looks sharp on every screen.
 */
class ViceBackdropView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val cityLeft = Path()
    private val cityRight = Path()
    private val leaf = Path()

    private var w = 0f
    private var h = 0f
    private var horizon = 0f
    private var sunX = 0f
    private var sunY = 0f
    private var sunR = 0f
    private var skyShader: LinearGradient? = null
    private var seaShader: LinearGradient? = null
    private var bottomFade: LinearGradient? = null
    private var sunShader: RadialGradient? = null

    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(width: Int, height: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(width, height, oldw, oldh)
        w = width.toFloat()
        h = height.toFloat()
        horizon = h * 0.62f
        sunX = w * 0.72f
        sunY = horizon * 0.78f
        sunR = minOf(w, h) * 0.23f

        skyShader = LinearGradient(
            0f, 0f, 0f, horizon,
            intArrayOf(
                Color.parseColor("#08031C"),
                Color.parseColor("#1D0B45"),
                Color.parseColor("#5E1A70"),
                Color.parseColor("#C93A78"),
                Color.parseColor("#FF8A5B")
            ),
            floatArrayOf(0f, 0.28f, 0.55f, 0.82f, 1f), Shader.TileMode.CLAMP
        )

        sunShader = RadialGradient(
            sunX, sunY, sunR,
            intArrayOf(
                Color.parseColor("#FFFFF4BC"),
                Color.parseColor("#FFFFC46B"),
                Color.parseColor("#FFFF5E91"),
                Color.parseColor("#00FF5E91")
            ),
            floatArrayOf(0f, 0.42f, 0.78f, 1f), Shader.TileMode.CLAMP
        )

        seaShader = LinearGradient(
            0f, horizon, 0f, h,
            intArrayOf(
                Color.parseColor("#3A155C"),
                Color.parseColor("#111443"),
                Color.parseColor("#06061A")
            ),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )

        bottomFade = LinearGradient(
            0f, h * 0.55f, 0f, h,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#CC05030F")),
            null, Shader.TileMode.CLAMP
        )

        buildSkyline()
        buildLeaf()
    }

    private fun buildSkyline() {
        cityLeft.reset()
        cityRight.reset()

        // Simple deterministic block rows, kept to the two sides so the sun
        // stays clear in the middle.
        val ground = horizon + h * 0.012f
        var x = 0f
        var i = 0
        while (x < w * 0.46f) {
            val bw = w * (0.028f + ((i * 7) % 5) * 0.008f)
            val bh = h * (0.035f + ((i * 11) % 7) * 0.014f)
            cityLeft.addRect(x, ground - bh, x + bw, ground, Path.Direction.CW)
            x += bw + w * 0.004f
            i++
        }

        x = w * 0.84f
        i = 0
        while (x < w) {
            val bw = w * (0.03f + ((i * 5) % 4) * 0.009f)
            val bh = h * (0.04f + ((i * 9) % 6) * 0.016f)
            cityRight.addRect(x, ground - bh, minOf(w, x + bw), ground, Path.Direction.CW)
            x += bw + w * 0.004f
            i++
        }
    }

    private fun buildLeaf() {
        leaf.reset()
        leaf.moveTo(0f, 0f)
        leaf.cubicTo(8f, -15f, 30f, -22f, 68f, -4f)
        leaf.cubicTo(42f, -6f, 30f, 0f, 24f, 12f)
        leaf.cubicTo(34f, 8f, 46f, 12f, 58f, 22f)
        leaf.cubicTo(34f, 18f, 16f, 16f, 0f, 0f)
        leaf.close()
    }

    override fun onDraw(canvas: Canvas) {
        if (w <= 0f || h <= 0f) return
        val sky = skyShader ?: return
        val sun = sunShader ?: return
        val sea = seaShader ?: return

        // Sky
        paint.shader = sky
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, horizon, paint)
        paint.shader = null

        // Stars
        for (i in 0 until 44) {
            val sx = ((i * 73) % 97) / 97f * w
            val sy = ((i * 37) % 41) / 41f * horizon * 0.52f
            paint.color = Color.argb(70 + (i * 29) % 120, 255, 236, 255)
            canvas.drawCircle(sx, sy, 0.8f + (i % 3) * 0.55f, paint)
        }

        // Sun with neon halo
        paint.shader = sun
        canvas.drawCircle(sunX, sunY, sunR, paint)
        paint.shader = null

        // Retro stripes across the lower sun.
        paint.color = Color.parseColor("#D95A1C6E")
        val stripeTop = sunY + sunR * 0.18f
        val gap = sunR * 0.17f
        for (i in 0 until 4) {
            val top = stripeTop + i * gap
            val height = sunR * (0.035f + i * 0.02f)
            rect.set(sunX - sunR, top, sunX + sunR, top + height)
            canvas.drawRect(rect, paint)
        }

        // Sea
        paint.shader = sea
        canvas.drawRect(0f, horizon, w, h, paint)
        paint.shader = null

        // Sun reflection on the water.
        for (i in 0 until 15) {
            val t = i / 14f
            val y = horizon + h * 0.018f + t * (h - horizon) * 0.42f
            val halfW = sunR * (0.85f - t * 0.55f) * (0.7f + ((i * 13) % 5) * 0.08f)
            val alpha = (150 * (1f - t * 0.82f)).toInt()
            paint.color = Color.argb(alpha, 255, 190 - (t * 50).toInt(), 130)
            rect.set(sunX - halfW, y, sunX + halfW, y + h * 0.008f + t * h * 0.004f)
            canvas.drawRoundRect(rect, 99f, 99f, paint)
        }

        // Horizon glow
        paint.color = Color.parseColor("#B3FFC27A")
        canvas.drawRect(0f, horizon - h * 0.003f, w, horizon + h * 0.004f, paint)

        // City silhouettes
        paint.color = Color.parseColor("#F20C0624")
        canvas.drawPath(cityLeft, paint)
        canvas.drawPath(cityRight, paint)

        // A few lit windows in the city blocks.
        for (i in 0 until 26) {
            val bx = ((i * 53) % 43) / 43f * w * 0.44f
            val by = horizon - h * (0.012f + ((i * 17) % 9) * 0.008f)
            paint.color = if (i % 3 == 0) Color.parseColor("#CCFF5FA2") else Color.parseColor("#B34DE8FF")
            canvas.drawRect(bx, by, bx + w * 0.006f, by + h * 0.007f, paint)
        }
        for (i in 0 until 12) {
            val bx = w * 0.85f + ((i * 31) % 29) / 29f * w * 0.14f
            val by = horizon - h * (0.014f + ((i * 19) % 8) * 0.009f)
            paint.color = if (i % 2 == 0) Color.parseColor("#CCFFD36B") else Color.parseColor("#B34DE8FF")
            canvas.drawRect(bx, by, bx + w * 0.006f, by + h * 0.007f, paint)
        }

        // Palm silhouettes in the corners.
        paint.color = Color.parseColor("#F5050310")
        drawPalm(canvas, w * 0.055f, h * 1.03f, w * 0.105f, h * 0.45f, w * 0.034f, false)
        drawPalm(canvas, w * 0.975f, h * 1.04f, -w * 0.115f, h * 0.42f, w * 0.036f, true)

        // Soft dark fade at the bottom so text stays easy to read.
        paint.shader = bottomFade
        canvas.drawRect(0f, h * 0.55f, w, h, paint)
        paint.shader = null
    }

    private fun drawPalm(
        canvas: Canvas,
        baseX: Float,
        baseY: Float,
        dx: Float,
        dy: Float,
        trunkW: Float,
        flip: Boolean
    ) {
        val crownX = baseX + dx
        val crownY = baseY + dy

        val trunk = Path()
        trunk.moveTo(baseX - trunkW * 0.5f, baseY)
        trunk.quadTo(
            baseX + dx * 0.25f - trunkW * 0.2f, baseY + dy * 0.55f,
            crownX - trunkW * 0.32f, crownY
        )
        trunk.lineTo(crownX + trunkW * 0.32f, crownY)
        trunk.quadTo(
            baseX + dx * 0.25f + trunkW * 0.35f, baseY + dy * 0.55f,
            baseX + trunkW * 0.58f, baseY
        )
        trunk.close()
        paint.style = Paint.Style.FILL
        canvas.drawPath(trunk, paint)

        val angles = floatArrayOf(-168f, -138f, -104f, -72f, -38f, -10f, 20f)
        val scales = floatArrayOf(0.88f, 1.05f, 1.0f, 1.02f, 1.04f, 0.94f, 0.72f)
        val unit = minOf(w, h) * 0.19f
        for (i in angles.indices) {
            canvas.save()
            canvas.translate(crownX, crownY)
            canvas.rotate(angles[i] + if (flip) 180f else 0f)
            canvas.scale(scales[i] * unit / 68f, scales[i] * unit / 68f)
            canvas.drawPath(leaf, paint)
            canvas.restore()
        }
        canvas.drawCircle(crownX, crownY, maxOf(trunkW * 0.42f, 3f), paint)
    }
}
