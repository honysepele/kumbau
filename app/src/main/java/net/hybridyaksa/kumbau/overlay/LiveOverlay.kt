package net.hybridyaksa.kumbau.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import net.hybridyaksa.kumbau.MainActivity
import net.hybridyaksa.kumbau.data.LiveMonitor
import net.hybridyaksa.kumbau.data.LogCategory
import java.util.Locale

/**
 * Small draggable window drawn over other apps (needs the "display over other apps" permission).
 * It lives in the VPN service, so it stays on screen after Kumbau's own UI is closed and shows
 * the live DNS counters plus the latest domains. Plain Views: no Compose, no extra service.
 *
 * All methods must be called on the main thread.
 */
class LiveOverlay(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var root: LinearLayout? = null
    private var statsView: TextView? = null
    private val rows = mutableListOf<TextView>()

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    fun show(onClose: () -> Unit) {
        if (root != null) return
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(120)
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = dp(236)
            setPadding(dp(12), dp(8), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0xE60B1020.toInt())
                setStroke(dp(1), 0x59FFFFFF)
            }
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "\u25CF KUMBAU LIVE"
            setTextColor(JADE)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
        }
        val close = TextView(context).apply {
            text = "\u2715"
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 14f
            setPadding(dp(14), dp(4), dp(2), dp(4))
            setOnClickListener { onClose() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(close)
        container.addView(header)

        val stats = TextView(context).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(4), 0, dp(4))
        }
        container.addView(stats)
        statsView = stats

        repeat(ROWS) {
            val row = TextView(context).apply {
                textSize = 10f
                typeface = Typeface.MONOSPACE
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(260)
            }
            rows += row
            container.addView(row)
        }

        // Drag by the header; tap the body to open Kumbau.
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        header.setOnTouchListener { _: View, e: MotionEvent ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = e.rawX
                    touchY = e.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - touchX).toInt()
                    params.y = startY + (e.rawY - touchY).toInt()
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }
        container.setOnClickListener {
            runCatching {
                context.startActivity(
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
        }

        val added = runCatching { wm.addView(container, params) }.isSuccess
        if (!added) {
            rows.clear()
            statsView = null
            return
        }
        root = container
        refresh()
        handler.postDelayed(tick, REFRESH_MS)
    }

    fun hide() {
        handler.removeCallbacks(tick)
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        statsView = null
        rows.clear()
    }

    private fun refresh() {
        val stats = statsView ?: return
        val (blocked, malware, allowed) = LiveMonitor.totals()
        val qps = String.format(Locale.US, "%.1f", LiveMonitor.queriesPerSecond())
        stats.text = "Blok $blocked \u00B7 Ancaman $malware \u00B7 Izin $allowed\n$qps query/dtk"

        val events = LiveMonitor.snapshot(rows.size)
        rows.forEachIndexed { i, tv ->
            val e = events.getOrNull(i)
            if (e == null) {
                tv.text = ""
            } else {
                tv.text = "\u25CF ${e.domain}"
                tv.setTextColor(
                    when (e.category) {
                        LogCategory.TRACKER -> JADE
                        LogCategory.MALWARE -> RED
                        LogCategory.ALLOWED -> 0xB3FFFFFF.toInt()
                    }
                )
            }
        }
    }

    private companion object {
        const val ROWS = 6
        const val REFRESH_MS = 500L
        val JADE = 0xFF5EEAD4.toInt()
        val RED = 0xFFFF6B6B.toInt()
    }
}
