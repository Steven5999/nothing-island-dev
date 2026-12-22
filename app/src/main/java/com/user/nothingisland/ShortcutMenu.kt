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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Cadre d'un menu d'appui long, en pixels : celui de la carte. */
class MenuFrame(val x: Int, val y: Int, val width: Int, val height: Int, val corner: Float) {
    fun params(type: Int) = WindowManager.LayoutParams(
        width, height, type,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).also {
        it.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        it.x = x; it.y = y
        it.fitInsetsTypes = 0 // y compte depuis le haut de l'écran, comme pour la carte
        it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
}

/** Menu des raccourcis : à la place et à la taille de la carte, fermé en touchant à côté ou au bout de 8 s. */
class ShortcutMenu(private val ctx: Context, private val wm: WindowManager) {
    private var view: View? = null
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private val autoClose = Runnable { close() }

    val isOpen get() = view != null
    var onClose: () -> Unit = {}

    fun open(ids: List<String>, type: Int, frame: MenuFrame, onPick: (String) -> Unit) {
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
        panel.setPadding(dp(10), dp(10), dp(10), dp(10))
        panel.background = GradientDrawable().apply {
            setColor(0xFF000000.toInt()); cornerRadius = minOf(frame.corner, frame.height / 2f); setStroke(dp(1), 0xFF2B2B2B.toInt())
        }
        val battery = ctx.getSystemService(android.os.BatteryManager::class.java)
            .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date())
        val date = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.FRANCE).format(java.util.Date())
        fun label(t: String, size: Float, col: Int) = TextView(ctx).apply {
            text = t; typeface = Fonts.dot(ctx); textSize = size; setTextColor(col); includeFontPadding = false; maxLines = 1
        }
        val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), 0, dp(10), 0) }
        head.addView(label(now, 22f, 0xFFFFFFFF.toInt()))
        head.addView(label("  ● " + date.uppercase(), 10f, 0xFFD71921.toInt()), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(label("$battery %", 13f, 0xFFB0B0B0.toInt()))
        panel.addView(head, LinearLayout.LayoutParams(-1, dp(30)))

        // La grille remplit tout le reste : on ajoute des rangées seulement s'il y a la place en hauteur
        val innerW = frame.width - dp(20)
        val innerH = frame.height - dp(20) - dp(30)
        val n = ids.size
        var rows = (n + 3) / 4
        while (rows > 1 && (innerH / rows < dp(52) && (n + rows - 2) / (rows - 1) <= innerW / dp(44))) rows--
        val cols = (n + rows - 1) / rows
        val cellH = innerH / rows
        val icon = minOf(dp(30), (cellH * 0.42f).toInt(), (innerW / cols * 0.5f).toInt())
        var index = 0
        ids.chunked(cols).forEach { line ->
            val row = LinearLayout(ctx)
            line.forEach { id ->
                val cell = cell(id, icon, cellH >= dp(42), reduced) { close(); Haptics.pulse(ctx, "gesture"); onPick(id) }
                row.addView(cell, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
                if (!reduced) {
                    cell.alpha = 0f; cell.translationY = -dp(10).toFloat()
                    cell.animate().alpha(1f).translationY(0f).setStartDelay(40L + 30L * index++).setDuration(220).start()
                }
            }
            repeat(cols - line.size) { row.addView(View(ctx), LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }) }
            panel.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        if (runCatching { wm.addView(panel, frame.params(type)) }.isFailure) return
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

    /** Tuile : pictogramme rouge et nom centrés. « Ouvrir » a un contour rouge. */
    private fun cell(id: String, iconPx: Int, named: Boolean, reduced: Boolean, onClick: () -> Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat(); setColor(0xFF141414.toInt())
            setStroke(dp(1), if (id == "open") 0xFFD71921.toInt() else 0xFF262626.toInt())
        }
        contentDescription = Shortcuts.label(ctx, id)
        addView(ImageView(ctx).apply { setImageBitmap(Shortcuts.icon(ctx, id, iconPx)) }, LinearLayout.LayoutParams(iconPx, iconPx))
        if (named) addView(TextView(ctx).apply {
            text = Shortcuts.label(ctx, id); typeface = Fonts.dot(ctx); textSize = 10f; setTextColor(0xFFFFFFFF.toInt())
            includeFontPadding = false; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
            setPadding(dp(2), 0, dp(2), 0)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        setOnClickListener { onClick() }
        setOnTouchListener { v, e ->
            if (!reduced) when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().setStartDelay(0).scaleX(0.9f).scaleY(0.9f).setDuration(90).start()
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
