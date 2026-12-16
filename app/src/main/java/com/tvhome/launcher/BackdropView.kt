package com.tvhome.launcher

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** The full-screen color background. Fades smoothly to the selected app's color. */
class BackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val strength = 0.55f
    private var tint: Int = AppRepository.NEUTRAL
    private var target: Int = AppRepository.NEUTRAL
    private var animator: ValueAnimator? = null

    private val basePaint = Paint().apply { color = 0xFF0A0606.toInt() }
    private val linearPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val radialPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint()

    init {
        setWillNotDraw(false)
    }

    fun animateTo(color: Int) {
        if (color == target) return
        target = color
        animator?.cancel()
        val from = tint
        val a = ValueAnimator.ofObject(ArgbEvaluator(), from, color)
        a.duration = 400
        a.addUpdateListener { va ->
            tint = va.animatedValue as Int
            rebuild()
            invalidate()
        }
        animator = a
        a.start()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    private fun withAlpha(c: Int, alpha: Float): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(c), Color.green(c), Color.blue(c))

    private fun rebuild() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        linearPaint.shader = LinearGradient(
            0f, 0f, w * 0.34f, h,
            withAlpha(tint, strength * 0.32f), withAlpha(tint, strength * 0.12f),
            Shader.TileMode.CLAMP
        )
        radialPaint.shader = RadialGradient(
            w * 0.88f, h * 0.12f, w * 0.8f,
            intArrayOf(withAlpha(tint, strength), withAlpha(tint, strength * 0.25f), withAlpha(tint, 0f)),
            floatArrayOf(0f, 0.45f, 0.75f),
            Shader.TileMode.CLAMP
        )
        shadePaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(0x73000000, 0x00000000, 0x00000000, 0xCC000000.toInt()),
            floatArrayOf(0f, 0.28f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPaint(basePaint)
        canvas.drawPaint(linearPaint)
        canvas.drawPaint(radialPaint)
        canvas.drawPaint(shadePaint)
    }
}
