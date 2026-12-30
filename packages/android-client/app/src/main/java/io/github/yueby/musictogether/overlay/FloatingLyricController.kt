package io.github.yueby.musictogether.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Lightweight WindowManager lyric overlay supporting both status-bar pinned mode
 * (touch-through) and draggable free-floating mode (lockable to touch-through).
 * Requires SYSTEM_ALERT_WINDOW only when enabled by the user.
 */
class FloatingLyricController(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val prefs = appContext.getSharedPreferences("floating_lyric_overlay", Context.MODE_PRIVATE)
    private var view: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var currentStatusBarMode: Boolean? = null
    private var currentLocked: Boolean? = null
    private var lastText: String? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun update(
        text: String,
        statusBarMode: Boolean,
        locked: Boolean,
    ) {
        if (!canDrawOverlays() || text.isBlank()) {
            hide()
            return
        }
        val needsRecreate = view == null || currentStatusBarMode != statusBarMode || currentLocked != locked
        if (needsRecreate) {
            hide()
            attach(statusBarMode, locked)
        }
        if (text != lastText) {
            lastText = text
            view?.text = text
        }
    }

    fun hide() {
        val current = view ?: return
        runCatching { windowManager?.removeViewImmediate(current) }
        view = null
        params = null
        currentStatusBarMode = null
        currentLocked = null
        lastText = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach(statusBarMode: Boolean, locked: Boolean) {
        val density = appContext.resources.displayMetrics.density
        val padH = (14f * density).roundToInt()
        val padV = (if (statusBarMode) 4f else 8f) * density
        val touchThrough = statusBarMode || locked

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (statusBarMode) WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS else 0) or
            (if (touchThrough) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0)

        val savedY = prefs.getInt(KEY_FLOATING_Y, (96f * density).roundToInt())
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = if (statusBarMode) (4f * density).roundToInt() else savedY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val label = TextView(appContext).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (statusBarMode) 12.5f else 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = (appContext.resources.displayMetrics.widthPixels * if (statusBarMode) 0.72f else 0.88f).roundToInt()
            setPadding(padH, padV.roundToInt(), padH, padV.roundToInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 999f * density
                setColor(Color.argb(if (statusBarMode) 150 else 175, 16, 18, 24))
                setStroke((1f * density).roundToInt().coerceAtLeast(1), Color.argb(48, 255, 255, 255))
            }
            if (!touchThrough) {
                var downY = 0f
                var startY = 0
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downY = event.rawY
                            startY = layoutParams.y
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val maxY = (appContext.resources.displayMetrics.heightPixels - 120 * density).roundToInt().coerceAtLeast(0)
                            layoutParams.y = (startY + (event.rawY - downY)).roundToInt().coerceIn(0, maxY)
                            runCatching { windowManager?.updateViewLayout(this, layoutParams) }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            prefs.edit().putInt(KEY_FLOATING_Y, layoutParams.y).apply()
                            true
                        }
                        else -> false
                    }
                }
            }
        }

        val added = runCatching { windowManager?.addView(label, layoutParams) }.isSuccess
        if (added) {
            view = label
            params = layoutParams
            currentStatusBarMode = statusBarMode
            currentLocked = locked
        }
    }

    private companion object {
        const val KEY_FLOATING_Y = "floating_y_px"
    }
}
