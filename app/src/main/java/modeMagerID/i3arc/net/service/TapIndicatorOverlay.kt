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
import kotlin.math.abs
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.util.canDrawOverlay

object TapIndicatorOverlay {
    private const val TAP_DURATION_MS = 560L
    private const val SWIPE_FADE_MS = 300L
    private val mainHandler = Handler(Looper.getMainLooper())

    fun show(context: Context, screenX: Float, screenY: Float) {
        val isA11yService = context is AccessibilityService
        val overlayCtx = if (isA11yService) context else context.applicationContext
        if (!isA11yService && !canDrawOverlay(overlayCtx)) return

        mainHandler.post {
            val density = overlayCtx.resources.displayMetrics.density
            val sizePx = (72f * density).toInt().coerceAtLeast(56)
            val half = sizePx / 2
            val tapColor = AppRepository.settings.tapIndicatorColor
            val view = TapRippleView(overlayCtx, density, tapColor)
            addOverlayView(
                overlayCtx = overlayCtx,
                isA11yService = isA11yService,
                view = view,
                width = sizePx,
                height = sizePx,
                x = screenX.toInt() - half,
                y = screenY.toInt() - half,
                removeAfterMs = TAP_DURATION_MS + 60L
            )
        }
    }

    fun showSwipe(
        context: Context,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        gestureDurationMs: Long = 260L
    ) {
        val isA11yService = context is AccessibilityService
        val overlayCtx = if (isA11yService) context else context.applicationContext
        if (!isA11yService && !canDrawOverlay(overlayCtx)) return

        mainHandler.post {
            val density = overlayCtx.resources.displayMetrics.density
            val pad = (28f * density).toInt().coerceAtLeast(24)
            val minSize = (64f * density).toInt().coerceAtLeast(48)

            val left = (minOf(startX, endX) - pad).toInt()
            val top = (minOf(startY, endY) - pad).toInt()
            val width = (abs(endX - startX) + pad * 2).toInt().coerceAtLeast(minSize)
            val height = (abs(endY - startY) + pad * 2).toInt().coerceAtLeast(minSize)

            val moveMs = gestureDurationMs.coerceIn(160L, 450L)
            val totalMs = moveMs + SWIPE_FADE_MS
            val tapColor = AppRepository.settings.tapIndicatorColor

            val view = SwipeTrailView(
                context = overlayCtx,
                density = density,
                primaryColor = tapColor,
                lx1 = startX - left,
                ly1 = startY - top,
                lx2 = endX - left,
                ly2 = endY - top,
                moveDurationMs = moveMs,
                totalDurationMs = totalMs
            )

            addOverlayView(
                overlayCtx = overlayCtx,
                isA11yService = isA11yService,
                view = view,
                width = width,
                height = height,
                x = left,
                y = top,
                removeAfterMs = totalMs + 60L
            )
        }
    }

    private fun addOverlayView(
        overlayCtx: Context,
        isA11yService: Boolean,
        view: View,
        width: Int,
        height: Int,
        x: Int,
        y: Int,
        removeAfterMs: Long
    ) {
        try {
            val wm = overlayCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
            val windowType = if (isA11yService) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            }

            val params = WindowManager.LayoutParams(
                width,
                height,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                this.x = x
                this.y = y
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
                        scheduleRemoval(appWm, view, removeAfterMs)
                        return
                    } catch (_: Exception) {
                    }
                }
            }

            if (added) {
                scheduleRemoval(wm, view, removeAfterMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun scheduleRemoval(wm: WindowManager?, view: View, delayMs: Long) {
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
        }, delayMs)
    }

    private class TapRippleView(context: Context, density: Float, primaryColor: Int) : View(context) {
        private var startUptimeMs = 0L

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (primaryColor and 0x00FFFFFF) or 0x55000000
            style = Paint.Style.FILL
        }
        private val ringOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4.6f * density
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 3.0f * density
        }
        private val dotOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF060908.toInt()
            style = Paint.Style.FILL
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.FILL
        }

        private val minRadius = 11f * density
        private val maxRadius = 30f * density
        private val dotRadius = 5.2f * density
        private val dotOutlineRadius = 7.4f * density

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
            val progress = (elapsed.toFloat() / TAP_DURATION_MS.toFloat()).coerceIn(0f, 1f)
            val inv = 1f - progress
            val eased = 1f - inv * inv * inv

            val cx = width * 0.5f
            val cy = height * 0.5f
            val radius = (minRadius + (maxRadius - minRadius) * eased)
                .coerceAtMost((minOf(width, height) * 0.5f) - ringOutlinePaint.strokeWidth)

            val ringAlpha = (inv * 255f).toInt().coerceIn(0, 255)
            val fillAlpha = (inv * 110f).toInt().coerceIn(0, 255)
            val dotAlpha = if (progress < 0.4f) 255 else (((1f - progress) / 0.6f) * 255f).toInt().coerceIn(0, 255)

            if (radius > 0f && ringAlpha > 0) {
                fillPaint.alpha = fillAlpha
                ringOutlinePaint.alpha = (ringAlpha * 0.85f).toInt()
                ringPaint.alpha = ringAlpha
                canvas.drawCircle(cx, cy, radius, fillPaint)
                canvas.drawCircle(cx, cy, radius, ringOutlinePaint)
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

    private class SwipeTrailView(
        context: Context,
        density: Float,
        primaryColor: Int,
        private val lx1: Float,
        private val ly1: Float,
        private val lx2: Float,
        private val ly2: Float,
        private val moveDurationMs: Long,
        private val totalDurationMs: Long
    ) : View(context) {
        private var startUptimeMs = 0L

        private val trailOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 6.5f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 4.0f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val headOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF060908.toInt()
            style = Paint.Style.FILL
        }
        private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE600.toInt()
            style = Paint.Style.FILL
        }

        private val headOutlineRadius = 9.5f * density
        private val headRadius = 6.8f * density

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
            val moveT = (elapsed.toFloat() / moveDurationMs.toFloat()).coerceIn(0f, 1f)
            val fadeT = if (elapsed <= moveDurationMs) {
                1f
            } else {
                (1f - ((elapsed - moveDurationMs).toFloat() / (totalDurationMs - moveDurationMs).coerceAtLeast(1L).toFloat()))
                    .coerceIn(0f, 1f)
            }

            val curX = lx1 + (lx2 - lx1) * moveT
            val curY = ly1 + (ly2 - ly1) * moveT
            val alpha = (fadeT * 255f).toInt().coerceIn(0, 255)

            if (alpha > 0) {
                trailOutlinePaint.alpha = (alpha * 0.85f).toInt()
                trailPaint.alpha = alpha
                canvas.drawLine(lx1, ly1, curX, curY, trailOutlinePaint)
                canvas.drawLine(lx1, ly1, curX, curY, trailPaint)

                headOutlinePaint.alpha = alpha
                headPaint.alpha = alpha
                canvas.drawCircle(curX, curY, headOutlineRadius, headOutlinePaint)
                canvas.drawCircle(curX, curY, headRadius, headPaint)
            }

            if (elapsed < totalDurationMs) {
                postInvalidateOnAnimation()
            }
        }
    }
}

