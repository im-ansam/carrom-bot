package io.github.carrombot

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast

/** One short-lived passive calibration window. Does not own pixels from another app or send input. */
@Suppress("MagicNumber")
internal object PullRulerWindow : DisplayManager.DisplayListener {
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { hide() }
    private var view: PullRulerView? = null
    private var display: Display? = null

    @Suppress("DEPRECATION")
    fun toggle(
        activity: Activity,
        stopCapture: () -> Unit,
    ) {
        if (view != null) {
            hide()
            Toast.makeText(activity, R.string.pull_ruler_hidden, Toast.LENGTH_SHORT).show()
            return
        }
        if (!Settings.canDrawOverlays(activity)) {
            Toast.makeText(activity, R.string.pull_ruler_needs_overlay, Toast.LENGTH_LONG).show()
            return
        }
        stopCapture()
        val shown = show(activity, activity.windowManager.defaultDisplay)
        Toast
            .makeText(
                activity,
                if (shown) R.string.pull_ruler_ready else R.string.pull_ruler_unavailable,
                Toast.LENGTH_LONG,
            ).show()
    }

    private fun show(
        context: Context,
        targetDisplay: Display,
    ): Boolean {
        hide()
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app) || !supported(targetDisplay)) return false

        val candidate = PullRulerView(app)
        val layout =
            WindowManager
                .LayoutParams(
                    116,
                    300,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.getAbsoluteGravity(Gravity.TOP or Gravity.START, View.LAYOUT_DIRECTION_LTR)
                    x = 870
                    y = 1330
                    title = "CarromBotPullRuler"
                    alpha = opacity(app)
                }
        view = candidate
        display = targetDisplay
        return try {
            app.getSystemService(WindowManager::class.java).addView(candidate, layout)
            app.getSystemService(DisplayManager::class.java).registerDisplayListener(this, handler)
            handler.postDelayed(timeout, TIMEOUT_MILLIS)
            true
        } catch (_: WindowManager.BadTokenException) {
            hide()
            false
        } catch (_: WindowManager.InvalidDisplayException) {
            hide()
            false
        } catch (_: SecurityException) {
            hide()
            false
        }
    }

    fun hide() {
        handler.removeCallbacks(timeout)
        val previous = view ?: return
        view = null
        display = null
        val app = previous.context
        app.getSystemService(DisplayManager::class.java).unregisterDisplayListener(this)
        if (previous.parent != null) {
            app.getSystemService(WindowManager::class.java).removeViewImmediate(previous)
        }
    }

    override fun onDisplayAdded(displayId: Int) = Unit

    override fun onDisplayRemoved(displayId: Int) {
        if (display?.displayId == displayId) hide()
    }

    override fun onDisplayChanged(displayId: Int) {
        val target = display ?: return
        if (target.displayId == displayId && !supported(target)) hide()
    }

    @Suppress("DEPRECATION")
    private fun supported(display: Display): Boolean {
        val metrics = DisplayMetrics()
        display.getRealMetrics(metrics)
        return PullRulerGeometry.supports(metrics.widthPixels, metrics.heightPixels, display.rotation)
    }

    private fun opacity(context: Context): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val limit = context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
            minOf(0.7f, limit / 2)
        } else {
            0.7f
        }

    private const val TIMEOUT_MILLIS = 300_000L
}

@Suppress("MagicNumber")
private class PullRulerView(
    context: Context,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 23f }
    private val location = IntArray(2)
    private val bands = PullRulerGeometry.targets.map { PullRulerGeometry.targetRows(it) to it.toString() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        getLocationOnScreen(location)
        for ((rows, label) in bands) {
            val top = (rows.first - location[1]).toFloat()
            val bottom = (rows.last - location[1] + 1).toFloat()
            paint.color = Color.BLACK
            canvas.drawRect(0f, top - 2f, 48f, bottom + 2f, paint)
            canvas.drawRoundRect(47f, top - 9f, 110f, bottom + 9f, 6f, 6f, paint)
            paint.color = Color.CYAN
            canvas.drawRect(1f, top, 45f, bottom, paint)
            paint.color = Color.WHITE
            canvas.drawText(label, 54f, bottom + 4f, paint)
        }
        val anchor = (PullRulerGeometry.BASE_ROW - location[1]).toFloat()
        paint.color = Color.BLACK
        canvas.drawRect(0f, anchor - 3f, 104f, anchor + 3f, paint)
        paint.color = Color.WHITE
        canvas.drawRect(1f, anchor - 1f, 102f, anchor + 1f, paint)
    }
}
