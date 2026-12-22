package modeMagerID.i3arc.net.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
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
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.groupThousands
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled

object FloatingPanel {
    fun show(context: Context) {
        if (!canDrawOverlay(context)) return
        try {
            context.startService(Intent(context, FloatingPanelService::class.java))
        } catch (_: Exception) {
        }
    }

    fun hide(context: Context) {
        context.stopService(Intent(context, FloatingPanelService::class.java))
    }
}

class FloatingPanelService : Service() {

    private val colorBg = 0xF5111513.toInt()
    private val colorBorder = 0xFF252C28.toInt()
    private val colorAccent = 0xFFB8F22C.toInt()
    private val colorText = 0xFFF4F7F5.toInt()
    private val colorMuted = 0xFF8E9992.toInt()
    private val colorError = 0xFFF87171.toInt()
    private val colorWarn = 0xFFFBBF24.toInt()
    private val colorSuccess = 0xFF34D399.toInt()
    private val colorDark = 0xFF0E1210.toInt()

    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null
    private var statusText: TextView? = null
    private var featuresText: TextView? = null
    private var batteryText: TextView? = null
    private var lastBattery = ""
    private var toggleButton: TextView? = null
    private var toggleBg: GradientDrawable? = null
    private val handler = Handler(Looper.getMainLooper())
    private var collapsed = false
    private var lastFeatures = ""
    private var lastStatus = ""

    private val refresh = object : Runnable {
        override fun run() {
            updatePanel()
            handler.postDelayed(this, 1000)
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
        val bg = roundedBg(colorBg, 16)
        bg.setStroke(dp(1), colorBorder)
        root.background = bg

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val title = TextView(this)
        title.text = "ModeMager"
        title.setTextColor(colorAccent)
        title.textSize = 12f
        title.setTypeface(title.typeface, Typeface.BOLD)
        header.addView(title, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val battery = TextView(this)
        battery.textSize = 10f
        battery.setTextColor(colorMuted)
        battery.setTypeface(battery.typeface, Typeface.BOLD)
        val batteryLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        batteryLp.leftMargin = dp(6)
        header.addView(battery, batteryLp)
        batteryText = battery

        header.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

        val close = TextView(this)
        close.text = "✕"
        close.setTextColor(colorMuted)
        close.textSize = 13f
        close.setPadding(dp(6), dp(2), dp(2), dp(2))
        close.setOnClickListener { stopSelf() }
        header.addView(close)
        root.addView(header)

        val status = TextView(this)
        status.textSize = 11f
        status.setTypeface(status.typeface, Typeface.BOLD)
        status.setPadding(0, dp(4), 0, dp(2))
        root.addView(status)
        statusText = status

        val features = TextView(this)
        features.textSize = 10f
        features.setTextColor(colorText)
        features.setPadding(0, dp(2), 0, dp(8))
        root.addView(features)
        featuresText = features

        val toggle = TextView(this)
        toggle.gravity = Gravity.CENTER
        toggle.textSize = 12f
        toggle.setTypeface(toggle.typeface, Typeface.BOLD)
        toggle.setPadding(dp(8), dp(8), dp(8), dp(8))
        val tb = roundedBg(colorAccent, 12)
        toggle.background = tb
        toggleBg = tb
        toggle.setOnClickListener {
            if (AppRepository.remainingCooldownSec() > 0) {
                AppRepository.clearAntiDetectCooldown()
            } else if (AppRepository.monitoring) {
                AppRepository.updateMonitoring(false)
            } else if (isAccessibilityEnabled(this)) {
                AppRepository.updateMonitoring(true)
            }
            updatePanel(force = true)
        }
        root.addView(toggle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        toggleButton = toggle

        val panelWidth = minOf(dp(152), resources.displayMetrics.widthPixels - dp(16))
        val p = WindowManager.LayoutParams(
            panelWidth,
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
                    } catch (_: Exception) {
                    }
                    true
                }
                else -> false
            }
        }

        wm.addView(root, p)
        panel = root
        updatePanel(force = true)
        handler.postDelayed(refresh, 1000)
    }

    private fun readBattery(): Pair<Int, Boolean>? {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return Pair(level * 100 / scale, charging)
    }

    private fun updatePanel(force: Boolean = false) {
        val bat = readBattery()
        val batStr = if (bat == null) "" else (if (bat.second) "⚡" else "") + bat.first + "%"
        if (force || batStr != lastBattery) {
            lastBattery = batStr
            batteryText?.text = batStr
            batteryText?.setTextColor(
                when {
                    bat == null -> colorMuted
                    bat.second -> colorSuccess
                    bat.first <= 15 -> colorError
                    else -> colorMuted
                }
            )
        }

        val s = AppRepository.settings
        val on = AppRepository.monitoring
        val connected = AppRepository.serviceConnected
        val cooldownSec = AppRepository.remainingCooldownSec()

        val status = when {
            !connected -> "● SERVICE MATI"
            cooldownSec > 0 -> {
                val m = cooldownSec / 60
                val sec = cooldownSec % 60
                String.format(Locale.US, "⏸ JEDA %d:%02d", m, sec)
            }
            on -> "● MONITOR ON"
            else -> "● MONITOR OFF"
        }
        val features = ArrayList<String>()
        if (s.humanizeInput) features.add("Anti-Deteksi")
        if (s.autoAuction) features.add("Auto Terima")
        if (s.autoOfferHighest) features.add("Auto Tawar Tertinggi")
        if (s.autoCourier) features.add("Auto Kurir")
        if (s.autoSkipOrder) features.add("Auto Skip")
        if (s.priceFilter) features.add(groupThousands(s.minPrice) + "-" + groupThousands(s.maxPrice))
        if (s.distanceFilter) features.add("Maks " + formatMeters(s.maxDistanceM))
        if (s.ratingFilter) features.add("★ ≥ " + String.format(Locale.US, "%.2f", s.minRating))
        if (s.addressFilter && s.addressKeyword.isNotBlank()) {
            features.add("Whitelist: " + AddressTemplates.count(s.addressKeyword))
        }
        if (s.addressBlacklistFilter && s.addressBlacklist.isNotBlank()) {
            features.add("Blacklist: " + AddressTemplates.count(s.addressBlacklist))
        }
        if (s.debugMode) features.add("Mode Debug")
        val featuresStr = if (features.isEmpty()) {
            "Tidak ada filter aktif"
        } else {
            features.joinToString("\n") { "✓ " + it }
        }

        if (force || status != lastStatus) {
            lastStatus = status
            statusText?.text = status
            statusText?.setTextColor(
                when {
                    !connected -> colorError
                    cooldownSec > 0 -> colorWarn
                    on -> colorSuccess
                    else -> colorMuted
                }
            )
        }
        if (force || featuresStr != lastFeatures) {
            lastFeatures = featuresStr
            featuresText?.text = featuresStr
        }

        featuresText?.visibility = if (collapsed) View.GONE else View.VISIBLE

        when {
            cooldownSec > 0 -> {
                toggleButton?.text = "LANJUT"
                toggleButton?.setTextColor(colorDark)
                toggleBg?.setColor(colorWarn)
            }
            on -> {
                toggleButton?.text = "STOP"
                toggleButton?.setTextColor(colorText)
                toggleBg?.setColor(colorError)
            }
            else -> {
                toggleButton?.text = "START"
                toggleButton?.setTextColor(colorDark)
                toggleBg?.setColor(colorAccent)
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        try {
            panel?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        panel = null
        super.onDestroy()
    }
}
