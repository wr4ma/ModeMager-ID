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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.formatMoney
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled

object FloatingPanel {
    fun show(context: Context) {
        if (!canDrawOverlay(context)) return
        try {
            context.startService(Intent(context, FloatingPanelService::class.java))
        } catch (e: Exception) {
            // Dipanggil dari latar belakang bisa ditolak sistem; abaikan agar tidak crash.
        }
    }

    fun hide(context: Context) {
        context.stopService(Intent(context, FloatingPanelService::class.java))
    }
}

class FloatingPanelService : Service() {

    private val colorBg = 0xF2151813.toInt()
    private val colorBorder = 0xFF262B22.toInt()
    private val colorAccent = 0xFFB8E52C.toInt()
    private val colorText = 0xFFF3F5EE.toInt()
    private val colorMuted = 0xFF9AA194.toInt()
    private val colorError = 0xFFFF6B6B.toInt()
    private val colorSuccess = 0xFF9BE04A.toInt()
    private val colorDark = 0xFF101210.toInt()

    // Warna khusus: saldo biru, pendapatan hijau, supaya mudah dibedakan sekilas.
    private val colorBalance = 0xFF5CC8FF.toInt()
    private val colorBalanceBg = 0x265CC8FF
    private val colorEarnings = 0xFF3DDC84.toInt()
    private val colorEarningsBg = 0x263DDC84

    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var statusText: TextView? = null
    private var featuresText: TextView? = null
    private var countersText: TextView? = null
    private var financeBox: LinearLayout? = null
    private var balanceTitle: TextView? = null
    private var balanceValue: TextView? = null
    private var earningsTitle: TextView? = null
    private var earningsValue: TextView? = null
    private var financeTime: TextView? = null
    private var lastFinance = ""
    private var toggleButton: TextView? = null
    private var toggleBg: GradientDrawable? = null
    private val handler = Handler(Looper.getMainLooper())
    private var collapsed = false
    private var lastFeatures = ""
    private var lastCounters = ""
    private var lastStatus = ""

    private val refresh = object : Runnable {
        override fun run() {
            updatePanel()
            handler.postDelayed(this, 700)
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
        root.setPadding(dp(12), dp(10), dp(12), dp(12))
        root.minimumWidth = dp(170)
        val bg = roundedBg(colorBg, 18)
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

        // Blok saldo & pendapatan: dipisah dari status/fitur dan diberi warna sendiri-sendiri.
        val fin = LinearLayout(this)
        fin.orientation = LinearLayout.VERTICAL
        fin.setPadding(0, dp(4), 0, dp(4))

        fun financeRow(titleColor: Int, bgColor: Int, defaultTitle: String): Triple<LinearLayout, TextView, TextView> {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(dp(10), dp(6), dp(10), dp(7))
            row.background = roundedBg(bgColor, 12)
            val t = TextView(this)
            t.text = defaultTitle
            t.textSize = 9f
            t.letterSpacing = 0.08f
            t.setTextColor(titleColor)
            t.setTypeface(t.typeface, Typeface.BOLD)
            val v = TextView(this)
            v.text = "—"
            v.textSize = 16f
            v.setTextColor(titleColor)
            v.setTypeface(v.typeface, Typeface.BOLD)
            row.addView(t)
            row.addView(v)
            return Triple(row, t, v)
        }

        val bal = financeRow(colorBalance, colorBalanceBg, "SALDO")
        val earn = financeRow(colorEarnings, colorEarningsBg, "PENDAPATAN")
        balanceTitle = bal.second
        balanceValue = bal.third
        earningsTitle = earn.second
        earningsValue = earn.third
        val gap = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        gap.bottomMargin = dp(6)
        fin.addView(bal.first, gap)
        fin.addView(earn.first, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        val finTime = TextView(this)
        finTime.textSize = 9f
        finTime.setTextColor(colorMuted)
        finTime.setPadding(dp(2), dp(4), 0, 0)
        fin.addView(finTime)
        financeTime = finTime
        root.addView(fin)
        financeBox = fin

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
        toggle.setPadding(dp(8), dp(8), dp(8), dp(8))
        val tb = roundedBg(colorAccent, 12)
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
                MotionEvent.ACTION_UP -> {
                    // Ketukan singkat pada header = lipat/buka panel.
                    val moved = Math.abs(event.rawX - touchX) + Math.abs(event.rawY - touchY)
                    if (moved < dp(8)) {
                        collapsed = !collapsed
                        updatePanel(force = true)
                    }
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

    private fun updatePanel(force: Boolean = false) {
        val s = AppRepository.settings
        val on = AppRepository.monitoring
        val connected = AppRepository.serviceConnected

        val status = when {
            !connected -> "● SERVICE MATI"
            on -> "● MONITORING ON"
            else -> "● MONITORING OFF"
        }
        val features = ArrayList<String>()
        if (s.autoAuction) features.add("Auto Terima Order")
        if (s.autoOfferHighest) features.add("Auto Tawar Tertinggi")
        if (s.autoCourier) features.add("Auto Kurir")
        if (s.autoSkipOrder) features.add("Auto Skip (swipe kanan)")
        if (s.priceFilter) features.add("Harga " + formatRupiah(s.minPrice) + " - " + formatRupiah(s.maxPrice))
        if (s.distanceFilter) features.add("Jarak maks " + formatMeters(s.maxDistanceM))
        if (s.ratingFilter) features.add("Rating min " + String.format(Locale.US, "%.2f", s.minRating))
        if (s.addressFilter && s.addressKeyword.isNotBlank()) {
            features.add("Whitelist tujuan: " + AddressTemplates.count(s.addressKeyword) + " area")
        }
        if (s.addressBlacklistFilter && s.addressBlacklist.isNotBlank()) {
            features.add("Blacklist tujuan: " + AddressTemplates.count(s.addressBlacklist) + " area")
        }
        val featuresStr = if (features.isEmpty()) {
            "Tidak ada fitur aktif"
        } else {
            features.joinToString("\n") { "✓ " + it }
        }

        val orders = AppRepository.orders
        val passed = orders.count { it.status == modeMagerID.i3arc.net.data.OrderStatus.PASSED }
        val rejected = orders.count { it.status == modeMagerID.i3arc.net.data.OrderStatus.REJECTED }
        val countersStr = "Terdeteksi " + orders.size + " · Lolos " + passed + " · Ditolak " + rejected

        // Hanya sentuh View jika ada perubahan, supaya panel tetap ringan.
        if (force || status != lastStatus) {
            lastStatus = status
            statusText?.text = status
            statusText?.setTextColor(
                when {
                    !connected -> colorError
                    on -> colorSuccess
                    else -> colorMuted
                }
            )
        }
        if (force || featuresStr != lastFeatures) {
            lastFeatures = featuresStr
            featuresText?.text = featuresStr
        }
        if (force || countersStr != lastCounters) {
            lastCounters = countersStr
            countersText?.text = countersStr
        }
        // Saldo & pendapatan (tetap tampil saat panel dilipat)
        financeBox?.visibility = if (s.showFinance) View.VISIBLE else View.GONE
        if (s.showFinance) {
            val f = AppRepository.finance
            val key = "" + f.balance + "|" + f.balanceLabel + "|" + f.earnings + "|" + f.earningsLabel + "|" + f.updatedAt
            if (force || key != lastFinance) {
                lastFinance = key
                balanceTitle?.text = if (f.balanceLabel.isNotBlank()) f.balanceLabel.uppercase() else "SALDO"
                balanceValue?.text = f.balance?.let { formatMoney(it) } ?: "—"
                earningsTitle?.text = if (f.earningsLabel.isNotBlank()) f.earningsLabel.uppercase() else "PENDAPATAN"
                earningsValue?.text = f.earnings?.let { formatMoney(it) } ?: "—"
                financeTime?.text = if (f.updatedAt > 0L) {
                    "diperbarui " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(f.updatedAt))
                } else {
                    "buka layar saldo/pendapatan di inDrive"
                }
            }
        }

        val vis = if (collapsed) View.GONE else View.VISIBLE
        featuresText?.visibility = vis
        countersText?.visibility = vis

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
