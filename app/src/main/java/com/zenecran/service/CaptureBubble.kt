package com.zenecran.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView

/** Petite bulle 📸 déplaçable, affichée par-dessus toutes les applis quand le mode capture est actif. */
class CaptureBubble(private val service: AccessibilityService, private val onTap: () -> Unit) {
    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: TextView? = null
    private var lp: WindowManager.LayoutParams? = null

    val isShowing: Boolean get() = view != null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (view != null) return
        val dm = service.resources.displayMetrics
        val size = (56 * dm.density).toInt()
        val v = TextView(service).apply {
            text = "📸"
            textSize = 22f
            gravity = Gravity.CENTER
            contentDescription = "Capturer cet écran"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xE63DDBB0.toInt())
                setStroke((2 * dm.density).toInt(), 0xFFFFFFFF.toInt())
            }
            elevation = 8 * dm.density
        }
        val p = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - size - (12 * dm.density).toInt()
            y = dm.heightPixels / 3
        }
        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (moved || dx * dx + dy * dy > slop * slop) {
                        moved = true
                        p.x = (startX + dx).toInt()
                        p.y = (startY + dy).toInt()
                        try {
                            wm.updateViewLayout(v, p)
                        } catch (_: Exception) {
                        }
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) onTap()
            }
            true
        }
        try {
            wm.addView(v, p)
            view = v
            lp = p
            Log.i("ZenEcran", "BUBBLE x=${p.x + size / 2} y=${p.y + size / 2}")
        } catch (e: Exception) {
            Log.e("ZenEcran", "bulle", e)
        }
    }

    fun setVisible(visible: Boolean) {
        view?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
    }

    fun hide() {
        view?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        view = null
        lp = null
    }
}
