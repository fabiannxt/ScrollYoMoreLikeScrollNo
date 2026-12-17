package io.github.fabiannxt.scrollno.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import io.github.fabiannxt.scrollno.R
import io.github.fabiannxt.scrollno.ui.DarkTe
import io.github.fabiannxt.scrollno.ui.LightTe

/**
 * Pausen-Bildschirm über Instagram (Bedienungshilfen-Overlay, keine zusätzliche Berechtigung).
 * Fängt alle Berührungen ab. „Weiter“ geht erst, wenn der Countdown abgelaufen ist.
 * Im TE-Stil, mit normalen Android-Views (Compose braucht im Dienst zu viel Drumherum).
 */
class PauseOverlay(private val context: Context, private val windows: WindowManager) {

    private val handler = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var remaining = 0
    private var tick: Runnable? = null

    val isShowing get() = root != null

    fun show(text: String, seconds: Int, onDone: () -> Unit, onLeave: () -> Unit) {
        if (root != null) return
        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val te = if (dark) DarkTe else LightTe
        val bg = te.bg.toArgb()
        val fg = te.text.toArgb()
        val muted = te.muted.toArgb()
        val signal = te.signal.toArgb()
        val onSignal = te.onSignal.toArgb()
        val line = te.line.toArgb()

        val mono = font(R.font.space_mono)
        val grotesk = font(R.font.space_grotesk, 600)
        val doto = font(R.font.doto, 900)

        val label = TextView(context).apply {
            this.text = "PAUSE"
            typeface = mono
            setTextColor(signal)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
        }
        val question = TextView(context).apply {
            this.text = text
            typeface = grotesk
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(24))
        }
        val countdown = TextView(context).apply {
            typeface = doto
            setTextColor(fg)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 72f)
            gravity = Gravity.CENTER
        }
        val hint = TextView(context).apply {
            this.text = "Atme kurz durch."
            typeface = grotesk
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(32))
        }
        val next = button("Weiter", grotesk, onSignal, fill = signal, stroke = signal)
        val leave = button("Instagram verlassen", grotesk, fg, fill = bg, stroke = line)

        fun render() {
            countdown.text = remaining.toString()
            val ready = remaining <= 0
            next.isEnabled = ready
            next.alpha = if (ready) 1f else 0.35f
            countdown.alpha = if (ready) 0.35f else 1f
        }
        next.setOnClickListener { if (remaining <= 0) onDone() }
        leave.setOnClickListener { onLeave() }

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
            addView(label)
            addView(question)
            addView(countdown)
            addView(hint)
            addView(next, fullWidth())
            addView(View(context), LinearLayout.LayoutParams(1, dp(12)))
            addView(leave, fullWidth())
        }
        val frame = FrameLayout(context).apply {
            setBackgroundColor(bg)
            isClickable = true // alle Berührungen abfangen
            isFocusable = false
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }

        try {
            windows.addView(frame, params)
        } catch (_: RuntimeException) {
            return
        }
        root = frame
        remaining = seconds
        render()
        val r = object : Runnable {
            override fun run() {
                if (root == null) return
                if (remaining > 0) remaining--
                render()
                if (remaining > 0) handler.postDelayed(this, 1_000)
            }
        }
        tick = r
        handler.postDelayed(r, 1_000)
    }

    fun hide() {
        tick?.let(handler::removeCallbacks)
        tick = null
        val v = root ?: return
        root = null
        try {
            windows.removeView(v)
        } catch (_: RuntimeException) {
        }
    }

    private fun button(text: String, typeface: Typeface?, textColor: Int, fill: Int, stroke: Int) =
        TextView(context).apply {
            this.text = text
            this.typeface = typeface
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(fill)
                setStroke(dp(1), stroke)
            }
            isClickable = true
        }

    private fun fullWidth() =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

    private fun font(res: Int, weight: Int? = null): Typeface? {
        val base = try {
            ResourcesCompat.getFont(context, res)
        } catch (_: Exception) {
            null
        } ?: return null
        return if (weight != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Typeface.create(base, weight, false) else base
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
}
