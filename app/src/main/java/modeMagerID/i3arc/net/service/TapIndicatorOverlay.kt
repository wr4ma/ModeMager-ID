package modeMagerID.i3arc.net.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import modeMagerID.i3arc.net.util.canDrawOverlay

object TapIndicatorOverlay {
    private const val DURATION_MS = 420L
    private val mainHandler = Handler(Looper.getMainLooper())

    fun show(context: Context, screenX: Float, screenY: Float) {
        val isA11yService = context is AccessibilityService
        val overlayCtx = if (isA11yService) context else context.applicationContext
        if (!isA11yService && !canDrawOverlay(overlayCtx)) return

        mainHandler.post {
            try {
                val wm = overlayCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
                val density = overlayCtx.resources.displayMetrics.density
                val sizePx = (64f * density).toInt().coerceAtLeast(48)
                val half = sizePx / 2

                val view = TapRippleView(overlayCtx, density)
                val windowType = if (isA11yService) {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                }

                val params = WindowManager.LayoutParams(
                    sizePx,
                    sizePx,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = screenX.toInt() - half
                    y = screenY.toInt() - half
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

                var added = false
                try {
                    wm.addView(view, params)
                    added = true
                } catch (_: Exception) {
                    if (isA11yService && canDrawOverlay(overlayCtx)) {
                        try {
                            params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            val appWm = overlayCtx.applicationContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                            appWm?.addView(view, params)
                            added = true
                            scheduleRemoval(appWm, view)
                            return@post
                        } catch (_: Exception) {
                        }
                    }
                }

                if (added) {
                    scheduleRemoval(wm, view)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun scheduleRemoval(wm: WindowManager?, view: View) {
        if (wm == null) return
        mainHandler.postDelayed({
            try {
                if (view.isAttachedToWindow) {
                    wm.removeViewImmediate(view)
                }
            } catch (_: Exception) {
                try {
                    wm.removeView(view)
                } catch (_: Exception) {
                }
            }
        }, DURATION_MS + 60L)
    }

    private class TapRippleView(context: Context, private val density: Float) : View(context) {
        private var startUptimeMs = 0L

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x5500F0FF
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF00F0FF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
        }
        private val dotOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF060908.toInt()
            style = Paint.Style.FILL
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8F22C.toInt()
            style = Paint.Style.FILL
        }

        private val minRadius = 10f * density
        private val maxRadius = 27f * density
        private val dotRadius = 4.5f * density
        private val dotOutlineRadius = 6.0f * density

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            startUptimeMs = SystemClock.uptimeMillis()
            postInvalidateOnAnimation()
        }

        override fun onDraw(canvas: Canvas) {
            if (startUptimeMs == 0L) {
                startUptimeMs = SystemClock.uptimeMillis()
            }
            val elapsed = SystemClock.uptimeMillis() - startUptimeMs
            val progress = (elapsed.toFloat() / DURATION_MS.toFloat()).coerceIn(0f, 1f)
            val inv = 1f - progress
            val eased = 1f - inv * inv * inv

            val cx = width * 0.5f
            val cy = height * 0.5f
            val radius = (minRadius + (maxRadius - minRadius) * eased)
                .coerceAtMost((minOf(width, height) * 0.5f) - ringPaint.strokeWidth)

            val ringAlpha = (inv * 255f).toInt().coerceIn(0, 255)
            val fillAlpha = (inv * 90f).toInt().coerceIn(0, 255)
            val dotAlpha = if (progress < 0.35f) 255 else (((1f - progress) / 0.65f) * 255f).toInt().coerceIn(0, 255)

            if (radius > 0f && ringAlpha > 0) {
                fillPaint.alpha = fillAlpha
                ringPaint.alpha = ringAlpha
                canvas.drawCircle(cx, cy, radius, fillPaint)
                canvas.drawCircle(cx, cy, radius, ringPaint)
            }

            if (dotAlpha > 0) {
                dotOutlinePaint.alpha = dotAlpha
                dotPaint.alpha = dotAlpha
                canvas.drawCircle(cx, cy, dotOutlineRadius, dotOutlinePaint)
                canvas.drawCircle(cx, cy, dotRadius, dotPaint)
            }

            if (progress < 1f) {
                postInvalidateOnAnimation()
            }
        }
    }
}

