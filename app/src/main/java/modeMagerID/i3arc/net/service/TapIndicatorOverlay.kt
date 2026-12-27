package modeMagerID.i3arc.net.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import modeMagerID.i3arc.net.util.canDrawOverlay

object TapIndicatorOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())

    fun show(context: Context, screenX: Float, screenY: Float) {
        val appCtx = context.applicationContext
        if (!canDrawOverlay(appCtx)) return

        mainHandler.post {
            try {
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
                val density = appCtx.resources.displayMetrics.density
                val sizePx = (44f * density).toInt().coerceAtLeast(36)
                val half = sizePx / 2

                val view = TapRippleView(appCtx, density)
                val params = WindowManager.LayoutParams(
                    sizePx,
                    sizePx,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = screenX.toInt() - half
                    y = screenY.toInt() - half
                }

                wm.addView(view, params)
                view.scaleX = 0.65f
                view.scaleY = 0.65f
                view.alpha = 0.95f
                view.animate()
                    .scaleX(1.35f)
                    .scaleY(1.35f)
                    .alpha(0f)
                    .setDuration(340L)
                    .start()

                mainHandler.postDelayed({
                    try {
                        wm.removeViewImmediate(view)
                    } catch (_: Exception) {
                        try {
                            wm.removeView(view)
                        } catch (_: Exception) {
                        }
                    }
                }, 380L)
            } catch (_: Exception) {
            }
        }
    }

    private class TapRippleView(context: Context, density: Float) : View(context) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3300F0FF
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF00F0FF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8F22C.toInt()
            style = Paint.Style.FILL
        }
        private val dotRadius = 3.5f * density

        override fun onDraw(canvas: Canvas) {
            val cx = width * 0.5f
            val cy = height * 0.5f
            val radius = (minOf(width, height) * 0.5f) - ringPaint.strokeWidth
            if (radius > 0f) {
                canvas.drawCircle(cx, cy, radius, fillPaint)
                canvas.drawCircle(cx, cy, radius, ringPaint)
            }
            canvas.drawCircle(cx, cy, dotRadius, dotPaint)
        }
    }
}
