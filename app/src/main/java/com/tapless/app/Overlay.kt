package com.tapless.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Dusre apps ke upar chhota sa panel: abhi kya ho raha hai, STOP button,
 * aur bade kaam se pehle Haan/Nahi poochne ke liye.
 */
class Overlay(private val svc: TaplessService, private val onStop: () -> Unit) {
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var box: LinearLayout? = null
    private var status: TextView? = null
    private var confirmRow: LinearLayout? = null
    private var hideTask: Runnable? = null
    @Volatile private var latch: CountDownLatch? = null
    @Volatile private var answer = false

    private fun dp(v: Int) = (v * svc.resources.displayMetrics.density).toInt()

    private fun chip(label: String, color: Int, click: () -> Unit): TextView {
        val t = TextView(svc)
        t.text = label
        t.setTextColor(Color.WHITE)
        t.textSize = 14f
        t.gravity = Gravity.CENTER
        t.setPadding(dp(14), dp(8), dp(14), dp(8))
        val bg = GradientDrawable()
        bg.setColor(color)
        bg.cornerRadius = dp(14).toFloat()
        t.background = bg
        t.setOnClickListener { click() }
        return t
    }

    fun show(first: String) {
        h.post {
            hideTask?.let { h.removeCallbacks(it) }
            hideTask = null
            if (box != null) {
                status?.text = first
                return@post
            }
            val tv = TextView(svc)
            tv.setTextColor(Color.WHITE)
            tv.textSize = 13f
            tv.maxLines = 3
            tv.text = first

            val stop = chip("STOP", 0xFFD32F2F.toInt()) { onStop() }
            val yes = chip("Haan", 0xFF2E7D32.toInt()) { answer = true; latch?.countDown() }
            val no = chip("Nahi", 0xFF616161.toInt()) { answer = false; latch?.countDown() }

            val crow = LinearLayout(svc)
            crow.orientation = LinearLayout.HORIZONTAL
            crow.visibility = View.GONE
            crow.setPadding(0, dp(6), 0, 0)
            crow.addView(yes)
            val gap = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            gap.leftMargin = dp(8)
            crow.addView(no, gap)

            val top = LinearLayout(svc)
            top.orientation = LinearLayout.HORIZONTAL
            top.gravity = Gravity.CENTER_VERTICAL
            top.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            top.addView(stop)

            val b = LinearLayout(svc)
            b.orientation = LinearLayout.VERTICAL
            b.setPadding(dp(12), dp(8), dp(12), dp(8))
            val bg = GradientDrawable()
            bg.setColor(0xEE1E1E1E.toInt())
            bg.cornerRadius = dp(16).toFloat()
            b.background = bg
            b.addView(top)
            b.addView(crow)

            val lp = WindowManager.LayoutParams(
                (svc.resources.displayMetrics.widthPixels * 0.62).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            lp.y = dp(24)
            try {
                wm.addView(b, lp)
                box = b
                status = tv
                confirmRow = crow
            } catch (e: Exception) {
                // Overlay na dikhe to bhi kaam chalta rahe
            }
        }
    }

    fun setStatus(t: String) {
        h.post { status?.text = t }
    }

    /** Background thread se bulao. Haan to true, Nahi/timeout to false. */
    fun confirm(q: String): Boolean {
        val l = CountDownLatch(1)
        latch = l
        answer = false
        h.post {
            status?.text = q
            confirmRow?.visibility = View.VISIBLE
        }
        l.await(60, TimeUnit.SECONDS)
        h.post { confirmRow?.visibility = View.GONE }
        return answer
    }

    fun hideLater(ms: Long) {
        h.post {
            hideTask?.let { h.removeCallbacks(it) }
            val r = Runnable { hideNow() }
            hideTask = r
            h.postDelayed(r, ms)
        }
    }

    private fun hideNow() {
        box?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        box = null
        status = null
        confirmRow = null
    }
}
