package modeMagerID.i3arc.net.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled

object FloatingPanel {
    fun show(context: Context) {
        if (!canDrawOverlay(context)) return
        context.startService(Intent(context, FloatingPanelService::class.java))
    }

    fun hide(context: Context) {
        context.stopService(Intent(context, FloatingPanelService::class.java))
    }
}

class FloatingPanelService : Service() {

    private val colorBg = 0xEE1A1D19.toInt()
    private val colorBorder = 0xFF30352C.toInt()
    private val colorAccent = 0xFFB8E52C.toInt()
    private val colorText = 0xFFF5F5F0.toInt()
    private val colorMuted = 0xFFA0A59B.toInt()
    private val colorError = 0xFFEF5350.toInt()
    private val colorSuccess = 0xFF8BC34A.toInt()
    private val colorDark = 0xFF101210.toInt()

    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var statusText: TextView? = null
    private var featuresText: TextView? = null
    private var countersText: TextView? = null
    private var toggleButton: TextView? = null
    private var toggleBg: GradientDrawable? = null
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            updatePanel()
            handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canDrawOverlay(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (panel == null) createPanel()
        return START_NOT_STICKY
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun roundedBg(color: Int, radiusDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    private fun createPanel() {
        AppRepository.init(applicationContext)
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(10), dp(8), dp(10), dp(10))
        root.minimumWidth = dp(170)
        val bg = roundedBg(colorBg, 14)
        bg.setStroke(dp(1), colorBorder)
        root.background = bg

        // Header: judul + tombol tutup (dapat digeser lewat header)
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val title = TextView(this)
        title.text = "ModeMager"
        title.setTextColor(colorAccent)
        title.textSize = 13f
        title.setTypeface(title.typeface, Typeface.BOLD)
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val close = TextView(this)
        close.text = "✕"
        close.setTextColor(colorMuted)
        close.textSize = 14f
        close.setPadding(dp(10), dp(2), dp(2), dp(2))
        close.setOnClickListener { stopSelf() }
        header.addView(close)
        root.addView(header)

        val status = TextView(this)
        status.textSize = 12f
        status.setTypeface(status.typeface, Typeface.BOLD)
        status.setPadding(0, dp(4), 0, dp(2))
        root.addView(status)
        statusText = status

        val features = TextView(this)
        features.textSize = 11f
        features.setTextColor(colorText)
        root.addView(features)
        featuresText = features

        val counters = TextView(this)
        counters.textSize = 10f
        counters.setTextColor(colorMuted)
        counters.setPadding(0, dp(6), 0, dp(6))
        root.addView(counters)
        countersText = counters

        val toggle = TextView(this)
        toggle.gravity = Gravity.CENTER
        toggle.textSize = 12f
        toggle.setTypeface(toggle.typeface, Typeface.BOLD)
        toggle.setPadding(dp(8), dp(6), dp(8), dp(6))
        val tb = roundedBg(colorAccent, 10)
        toggle.background = tb
        toggleBg = tb
        toggle.setOnClickListener {
            if (AppRepository.monitoring) {
                AppRepository.updateMonitoring(false)
            } else if (isAccessibilityEnabled(this)) {
                AppRepository.updateMonitoring(true)
            }
            updatePanel()
        }
        root.addView(toggle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        toggleButton = toggle

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.START
        p.x = dp(8)
        p.y = dp(80)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        header.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = p.x
                    startY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = startX + (event.rawX - touchX).toInt()
                    p.y = startY + (event.rawY - touchY).toInt()
                    try {
                        wm.updateViewLayout(root, p)
                    } catch (e: Exception) {
                        // abaikan
                    }
                    true
                }
                else -> false
            }
        }

        wm.addView(root, p)
        panel = root
        handler.post(refresh)
    }

    private fun updatePanel() {
        val s = AppRepository.settings
        val on = AppRepository.monitoring

        statusText?.text = if (on) "● MONITORING ON" else "● MONITORING OFF"
        statusText?.setTextColor(if (on) colorSuccess else colorError)

        val f = ArrayList<String>()
        if (s.autoAuction) f.add("Auto Terima Order")
        if (s.autoOfferHighest) f.add("Auto Tawar Tertinggi")
        if (s.autoCourier) f.add("Auto Kurir")
        if (s.autoSkipOrder) f.add("Auto Skip Order")
        if (s.priceFilter) f.add("Harga " + formatRupiah(s.minPrice) + " - " + formatRupiah(s.maxPrice))
        if (s.distanceFilter) f.add("Jarak maks " + formatMeters(s.maxDistanceM))
        if (s.ratingFilter) f.add("Rating min " + String.format(Locale.US, "%.2f", s.minRating))
        if (s.addressFilter && s.addressKeyword.isNotBlank()) f.add("Alamat: " + s.addressKeyword)
        featuresText?.text = if (f.isEmpty()) {
            "Tidak ada fitur aktif"
        } else {
            f.joinToString("\n") { "✓ " + it }
        }

        val orders = AppRepository.orders
        val passed = orders.count { it.status == modeMagerID.i3arc.net.data.OrderStatus.PASSED }
        val rejected = orders.count { it.status == modeMagerID.i3arc.net.data.OrderStatus.REJECTED }
        countersText?.text = "Terdeteksi " + orders.size + " · Lolos " + passed + " · Ditolak " + rejected

        toggleButton?.text = if (on) "STOP" else "START"
        toggleButton?.setTextColor(if (on) colorText else colorDark)
        toggleBg?.setColor(if (on) colorError else colorAccent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        try {
            panel?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {
            // abaikan
        }
        panel = null
        super.onDestroy()
    }
}
