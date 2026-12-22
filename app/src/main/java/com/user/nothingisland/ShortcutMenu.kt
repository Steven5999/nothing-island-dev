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

/** Apparence du menu, reprise de la carte (dimensions en pixels). */
class MenuStyle(val width: Int, val height: Int, val x: Int, val corner: Float, val bg: Int, val text: Int, val accent: Int)

/** Menu des raccourcis : même place et même taille que la carte, fermé en touchant à côté ou au bout de 8 s. */
class ShortcutMenu(private val ctx: Context, private val wm: WindowManager) {
    private var view: View? = null
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private val autoClose = Runnable { close() }

    val isOpen get() = view != null
    var onClose: () -> Unit = {}

    fun open(ids: List<String>, type: Int, y: Int, style: MenuStyle, onPick: (String) -> Unit) {
        close()
        if (ids.isEmpty()) return
        val reduced = Prefs.bool(ctx, "reduce_anim", false)
        val panel = object : LinearLayout(ctx) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
                return true
            }
        }
        val pad = dp(12)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(pad, dp(10), pad, dp(10))
        panel.background = GradientDrawable().apply {
            setColor(style.bg); cornerRadius = minOf(style.corner, style.height / 2f); setStroke(dp(1), 0xFF2B2B2B.toInt())
        }

        // En-tête : heure, date en accent, batterie dans une pastille
        val battery = ctx.getSystemService(android.os.BatteryManager::class.java)
            .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date())
        val date = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.FRANCE).format(java.util.Date())
        fun label(t: String, size: Float, col: Int) = TextView(ctx).apply {
            text = t; typeface = Fonts.dot(ctx); textSize = size; setTextColor(col); maxLines = 1; includeFontPadding = false
        }
        val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), 0, 0, 0) }
        head.addView(label(now, 22f, style.text))
        head.addView(label(date.uppercase(), 10f, style.accent).apply { setPadding(dp(8), 0, 0, 0) },
            LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label("$battery %", 11f, style.text).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xFF1A1A1A.toInt()) }
        })
        panel.addView(head, LinearLayout.LayoutParams(-1, -2))
        // Ligne en pointillés façon Nothing
        panel.addView(View(ctx).apply {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            background = GradientDrawable().apply { shape = GradientDrawable.LINE; setStroke(dp(2), 0xFF333333.toInt(), dp(2).toFloat(), dp(5).toFloat()) }
        }, LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(4); bottomMargin = dp(4) })

        // Grille : elle remplit exactement la place restante de la carte, quel que soit le nombre de raccourcis
        val cols = if (ids.size <= 4) ids.size else (ids.size + 1) / 2
        val lines = ids.chunked(cols)
        val cellW = (style.width - 2 * pad) / cols
        val cellH = (style.height - dp(20) - dp(38)) / lines.size
        var index = 0
        lines.forEach { line ->
            val row = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
            line.forEach { id ->
                val cell = cell(id, style, cellW, cellH, reduced) { close(); Haptics.pulse(ctx, "gesture"); onPick(id) }
                row.addView(cell, LinearLayout.LayoutParams(cellW, -1))
                if (!reduced) {
                    cell.alpha = 0f; cell.translationY = -dp(10).toFloat()
                    cell.animate().alpha(1f).translationY(0f).setStartDelay(40L + 30L * index++).setDuration(220).start()
                }
            }
            panel.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        val lp = WindowManager.LayoutParams(
            style.width, style.height, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.x = style.x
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

    private fun cell(id: String, style: MenuStyle, w: Int, h: Int, reduced: Boolean, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        val showLabel = h >= dp(46)
        // Tuile carrée, à la taille permise par la case
        val side = minOf(w - dp(8), h - dp(if (showLabel) 18 else 6), dp(58)).coerceAtLeast(dp(24))
        val main = id == "open" // « Ouvrir » est l'action principale : tuile pleine
        val iconPx = side * 11 / 24
        val tile = GradientDrawable().apply {
            cornerRadius = side * 0.32f
            setColor(if (main) style.accent else 0xFF161616.toInt())
            setStroke(dp(1), if (main) style.accent else 0xFF2E2E2E.toInt())
        }
        val image = ImageView(ctx).apply {
            setImageBitmap(Shortcuts.icon(ctx, id, iconPx))
            if (main) setColorFilter(0xFFFFFFFF.toInt())
        }
        val box = FrameLayout(ctx).apply {
            background = tile
            addView(image, FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER))
        }
        addView(box, LinearLayout.LayoutParams(side, side))
        if (showLabel) addView(TextView(ctx).apply {
            text = Shortcuts.label(ctx, id); typeface = Fonts.dot(ctx); textSize = 9f; setTextColor(style.text); alpha = 0.75f
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER; includeFontPadding = false
        }, LinearLayout.LayoutParams(w - dp(2), -2).apply { topMargin = dp(5) })
        contentDescription = Shortcuts.label(ctx, id)
        setOnClickListener { onClick() }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    tile.setStroke(dp(2), if (main) 0xFFFFFFFF.toInt() else style.accent)
                    if (!reduced) v.animate().setStartDelay(0).scaleX(0.9f).scaleY(0.9f).setDuration(90).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tile.setStroke(dp(1), if (main) style.accent else 0xFF2E2E2E.toInt())
                    if (!reduced) v.animate().setStartDelay(0).scaleX(1f).scaleY(1f).setDuration(200).start()
                }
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
