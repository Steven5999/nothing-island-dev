package com.user.nothingisland

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Menu des raccourcis : petite fenêtre sous l'île, fermée en touchant à côté ou au bout de 6 s. */
class ShortcutMenu(private val ctx: Context, private val wm: WindowManager) {
    private var view: View? = null
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private val autoClose = Runnable { close() }

    val isOpen get() = view != null
    var onClose: () -> Unit = {}

    fun open(ids: List<String>, type: Int, y: Int, onPick: (String) -> Unit) {
        close()
        if (ids.isEmpty()) return
        val reduced = Prefs.bool(ctx, "reduce_anim", false)
        val panel = object : LinearLayout(ctx) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
                return true
            }
        }
        panel.orientation = LinearLayout.VERTICAL
        panel.gravity = Gravity.CENTER_HORIZONTAL
        panel.setPadding(dp(8), dp(12), dp(8), dp(8))
        panel.background = GradientDrawable().apply {
            setColor(0xFF000000.toInt()); cornerRadius = dp(26).toFloat(); setStroke(dp(1), 0xFF2B2B2B.toInt())
        }
        val battery = ctx.getSystemService(android.os.BatteryManager::class.java)
            .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date())
        val date = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.FRANCE).format(java.util.Date())
        fun label(t: String, size: Float, col: Int) = TextView(ctx).apply { text = t; typeface = Fonts.dot(ctx); textSize = size; setTextColor(col) }
        val head = LinearLayout(ctx).apply { gravity = Gravity.BOTTOM; setPadding(dp(10), 0, dp(10), dp(10)) }
        head.addView(label(now, 28f, 0xFFFFFFFF.toInt()))
        head.addView(label("  ● " + date.uppercase(), 11f, 0xFFD71921.toInt()), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label("$battery %", 14f, 0xFFB0B0B0.toInt()))
        panel.addView(head, LinearLayout.LayoutParams(dp(68) * ids.size.coerceIn(3, 4), -2))
        var index = 0
        ids.chunked(4).forEach { line ->
            val row = LinearLayout(ctx)
            line.forEach { id ->
                val cell = cell(id, reduced) { close(); Haptics.pulse(ctx, "gesture"); onPick(id) }
                row.addView(cell, LinearLayout.LayoutParams(dp(68), LinearLayout.LayoutParams.WRAP_CONTENT))
                if (!reduced) {
                    cell.alpha = 0f; cell.translationY = -dp(10).toFloat()
                    cell.animate().alpha(1f).translationY(0f).setStartDelay(40L + 30L * index++).setDuration(220).start()
                }
            }
            panel.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.y = y
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        if (runCatching { wm.addView(panel, lp) }.isFailure) return
        view = panel
        if (!reduced) {
            panel.alpha = 0f; panel.scaleX = 0.8f; panel.scaleY = 0.6f
            panel.post {
                panel.pivotX = panel.width / 2f; panel.pivotY = 0f
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(1.4f)).start()
            }
        }
        panel.postDelayed(autoClose, 8000)
    }

    private fun cell(id: String, reduced: Boolean, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(0, 0, 0, dp(6))
        val circle = FrameLayout(ctx).apply {
            background = GradientDrawable().apply { cornerRadius = dp(15).toFloat(); setColor(0xFF141414.toInt()); setStroke(dp(1), 0x66D71921) }
            addView(ImageView(ctx).apply { setImageBitmap(Shortcuts.icon(ctx, id, dp(26))) }, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        }
        addView(circle, LinearLayout.LayoutParams(dp(56), dp(56)))
        addView(TextView(ctx).apply {
            text = Shortcuts.label(ctx, id); typeface = Fonts.dot(ctx); textSize = 10f; setTextColor(0xFFFFFFFF.toInt())
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(64), LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        setOnClickListener { onClick() }
        setOnTouchListener { v, e ->
            if (!reduced) when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().setStartDelay(0).scaleX(0.88f).scaleY(0.88f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().setStartDelay(0).scaleX(1f).scaleY(1f).setDuration(200).start()
            }
            false
        }
    }

    fun close() {
        val v = view ?: return
        view = null
        v.removeCallbacks(autoClose)
        runCatching { wm.removeView(v) }
        onClose()
    }
}
