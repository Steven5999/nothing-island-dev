package com.user.nothingisland

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextUtils
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView

/** Menu batterie faible (appui long) : niveau, autonomie estimée et actions. Se ferme à côté ou après 12 s. */
class BatteryMenu(private val ctx: Context, private val wm: WindowManager) {
    private var view: View? = null
    private var anim: ValueAnimator? = null
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private val autoClose = Runnable { close() }
    private val red = 0xFFD71921.toInt()

    val isOpen get() = view != null
    var onClose: () -> Unit = {}

    /** Barre de niveau : un trait plein, arrondi. */
    private inner class Bar : View(ctx) {
        var level = 0f
            set(v) { field = v; invalidate() }
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            val h = height.toFloat()
            p.color = 0xFF262626.toInt()
            c.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2f, h / 2f, p)
            p.color = GlyphView.batteryColor(level)
            c.drawRoundRect(0f, 0f, maxOf(width * level, h), h, h / 2f, h / 2f, p)
        }
    }

    /** Autonomie restante en millisecondes : prévision d'Android, sinon calcul d'après le courant consommé. */
    private fun remainingMs(): Long? {
        val system = runCatching { ctx.getSystemService(PowerManager::class.java).batteryDischargePrediction?.toMillis() }.getOrNull()
        val ms = system ?: run {
            val bm = ctx.getSystemService(BatteryManager::class.java)
            val charge = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).toLong() // µAh
            var current = Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE).toLong())
            if (current == 0L || current > 20_000_000L) current = Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toLong())
            if (current in 1 until 10_000) current *= 1000 // certains téléphones répondent en mA au lieu de µA
            if (charge <= 0 || current <= 0 || current > 20_000_000L) return null
            charge * 3_600_000L / current
        }
        return ms.takeIf { it in 5 * 60_000L..72 * 3_600_000L }
    }

    private fun label(t: String, size: Float, col: Int, strong: Boolean = false) = TextView(ctx).apply {
        text = t; textSize = size; setTextColor(col)
        typeface = Typeface.create(if (strong) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        includeFontPadding = false; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }

    private fun button(title: String, state: String, active: Boolean, onClick: () -> Unit) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), 0, dp(10), 0)
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat(); setColor(if (active) red else 0xFF161616.toInt()); setStroke(dp(1), 0xFF262626.toInt())
        }
        addView(label(title, 12f, 0xFFFFFFFF.toInt(), true))
        addView(label(state, 10f, if (active) 0xFFFFFFFF.toInt() else 0xFF9A9A9A.toInt()),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
        setOnClickListener { Haptics.pulse(ctx, "gesture"); onClick() }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().setStartDelay(0).scaleX(0.93f).scaleY(0.93f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().setStartDelay(0).scaleX(1f).scaleY(1f).setDuration(200).start()
            }
            false
        }
    }

    private fun openSettings(action: String) {
        close()
        runCatching { ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun open(type: Int, frame: MenuFrame) {
        close()
        val reduced = Prefs.bool(ctx, "reduce_anim", false)
        val panel = object : LinearLayout(ctx) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
                return true
            }
        }
        // Deux colonnes : la jauge à gauche, les actions à droite (tient dans la plus petite carte)
        panel.orientation = LinearLayout.HORIZONTAL
        panel.setPadding(dp(12), dp(12), dp(12), dp(12))
        panel.background = GradientDrawable().apply {
            setColor(0xFF000000.toInt()); cornerRadius = minOf(frame.corner, frame.height / 2f); setStroke(dp(1), 0xFF2B2B2B.toInt())
        }
        val level = ctx.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) / 100f
        val saver = ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
        val ms = remainingMs()
        val time = if (ms == null) "Autonomie inconnue" else {
            val min = ms / 60_000
            "≈ " + (if (min >= 60) "${min / 60} h %02d".format(min % 60) else "$min min") + " restantes"
        }
        val until = if (ms == null) "Pas d'estimation" else
            "Jusqu'à environ " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(java.util.Date(System.currentTimeMillis() + ms))

        val bar = Bar()
        val percent = label("${Math.round(level * 100)} %", 38f, 0xFFFFFFFF.toInt(), true)
        val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), 0, 0, 0) }
        fun line(v: View, top: Int, height: Int = -2) =
            left.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = dp(top) })
        line(label("Batterie faible", 11f, red, true), 0)
        line(percent, 4)
        line(bar, 8, dp(6))
        line(label(time, 12f, 0xFFFFFFFF.toInt()), 10)
        line(label(until, 10f, 0xFF9A9A9A.toInt()), 3)
        panel.addView(left, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(12) })

        // Android ne laisse pas une appli activer l'économie d'énergie : on ouvre le bon réglage
        val right = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        right.addView(button("Économie d'énergie", if (saver) "Activée" else "Ouvrir le réglage", saver) { openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        right.addView(button("Luminosité", "Ouvrir l'écran", false) { openSettings(Settings.ACTION_DISPLAY_SETTINGS) },
            LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) })
        right.addView(button("Île sobre", if (reduced) "Animations réduites" else "Réduire les animations", reduced) {
            Prefs.putBool(ctx, "reduce_anim", !reduced); close()
        }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) })
        panel.addView(right, LinearLayout.LayoutParams(0, -1, 1.15f))

        if (runCatching { wm.addView(panel, frame.params(type)) }.isFailure) return
        view = panel
        if (reduced) bar.level = level else {
            panel.alpha = 0f; panel.scaleX = 0.7f; panel.scaleY = 0.4f
            panel.post {
                panel.pivotX = panel.width / 2f; panel.pivotY = 0f
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(340).setInterpolator(OvershootInterpolator(1.2f)).start()
            }
            for (i in 0 until panel.childCount) panel.getChildAt(i).apply {
                alpha = 0f; translationY = dp(14).toFloat()
                animate().alpha(1f).translationY(0f).setStartDelay(90L + 55L * i).setDuration(300).start()
            }
            anim = ValueAnimator.ofFloat(0f, level).apply {
                duration = 900; startDelay = 150; interpolator = DecelerateInterpolator(1.8f)
                addUpdateListener { bar.level = it.animatedValue as Float }
                start()
            }
        }
        panel.postDelayed(autoClose, 12_000)
    }

    fun close() {
        val v = view ?: return
        view = null
        anim?.cancel(); anim = null
        v.removeCallbacks(autoClose)
        runCatching { wm.removeView(v) }
        onClose()
    }
}
