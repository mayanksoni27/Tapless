package com.tapless.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/** Gemini jaisa chaar-nok wala sitara, gradient rang ke saath. */
class SparkleView(c: Context) : View(c) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var anim: ValueAnimator? = null
    private var angle = 0f
    private var scale = 1f
    private var wantAnim = false

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f
        val k = r * 0.14f
        path.reset()
        path.moveTo(cx, cy - r)
        path.quadTo(cx + k, cy - k, cx + r, cy)
        path.quadTo(cx + k, cy + k, cx, cy + r)
        path.quadTo(cx - k, cy + k, cx - r, cy)
        path.quadTo(cx - k, cy - k, cx, cy - r)
        path.close()
        paint.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF4285F4.toInt(), 0xFF9B72CB.toInt(), 0xFFD96570.toInt()),
            null, Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.rotate(angle, width / 2f, height / 2f)
        canvas.scale(scale, scale, width / 2f, height / 2f)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    fun setAnimated(on: Boolean) {
        wantAnim = on
        if (on) startAnim() else stopAnim()
    }

    private fun startAnim() {
        if (anim != null || !isAttachedToWindow) return
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 2200
        a.repeatCount = ValueAnimator.INFINITE
        a.interpolator = LinearInterpolator()
        a.addUpdateListener { v ->
            val f = v.animatedValue as Float
            angle = f * 90f
            scale = 0.95f + 0.12f * sin(f * 2f * Math.PI.toFloat())
            invalidate()
        }
        anim = a
        a.start()
    }

    private fun stopAnim() {
        anim?.cancel()
        anim = null
        angle = 0f
        scale = 1f
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (wantAnim) startAnim()
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        anim = null
        super.onDetachedFromWindow()
    }
}
