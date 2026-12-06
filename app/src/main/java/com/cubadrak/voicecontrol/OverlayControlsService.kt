package com.cubadrak.voicecontrol

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

/** Tres controles circulares discretos, arrastrables y persistentes. */
class OverlayControlsService : Service() {
    private lateinit var windowManager: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val buttons = mutableMapOf<Int, TextView>()
    private val params = mutableMapOf<Int, WindowManager.LayoutParams>()
    private val preferences by lazy { getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createButtons()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    private fun createButtons() {
        val width = resources.displayMetrics.widthPixels
        val height = resources.displayMetrics.heightPixels
        val size = dp(BUTTON_SIZE_DP)

        for (number in 1..3) {
            val button = TextView(this).apply {
                text = number.toString()
                textSize = 12f
                setTextColor(Color.argb(225, 255, 255, 255))
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(82, 18, 25, 40))
                    setStroke(dp(1), Color.argb(125, 225, 235, 255))
                }
                elevation = dp(3).toFloat()
            }

            val defaultX = width - size / 2 - dp(12)
            val defaultY = (height * (number / 4f)).roundToInt()
                .coerceIn(size / 2 + dp(8), height - size / 2 - dp(8))
            val centerX = preferences.getInt("button_${number}_cx", defaultX)
                .coerceIn(size / 2, width - size / 2)
            val centerY = preferences.getInt("button_${number}_cy", defaultY)
                .coerceIn(size / 2, height - size / 2)

            val layout = WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = centerX - size / 2
                y = centerY - size / 2
            }

            attachDragBehavior(number, button, layout, size, width, height)
            windowManager.addView(button, layout)
            buttons[number] = button
            params[number] = layout
        }
    }

    private fun attachDragBehavior(
        number: Int,
        button: TextView,
        layout: WindowManager.LayoutParams,
        size: Int,
        width: Int,
        height: Int
    ) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0

        button.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = layout.x
                    startY = layout.y
                    view.alpha = 0.72f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layout.x = (startX + event.rawX - downX).roundToInt().coerceIn(0, width - size)
                    layout.y = (startY + event.rawY - downY).roundToInt().coerceIn(0, height - size)
                    windowManager.updateViewLayout(view, layout)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.alpha = 1f
                    preferences.edit()
                        .putInt("button_${number}_cx", layout.x + size / 2)
                        .putInt("button_${number}_cy", layout.y + size / 2)
                        .apply()
                    true
                }
                else -> true
            }
        }
    }

    /** Desactiva temporalmente la capa para que el toque alcance la app inferior. */
    fun performButtonTap(number: Int): Boolean {
        val button = buttons[number] ?: return false
        val layout = params[number] ?: return false
        val accessibility = VoiceAccessibilityService.instance ?: return false
        val size = dp(BUTTON_SIZE_DP)
        val x = layout.x + size / 2
        val y = layout.y + size / 2
        val oldFlags = layout.flags
        layout.flags = oldFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        windowManager.updateViewLayout(button, layout)
        handler.postDelayed({
            accessibility.tapAt(x.toFloat(), y.toFloat())
            handler.postDelayed({
                layout.flags = oldFlags
                if (button.isAttachedToWindow) windowManager.updateViewLayout(button, layout)
            }, 250)
        }, 80)
        return true
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        buttons.values.forEach { view ->
            try { windowManager.removeView(view) } catch (_: Exception) { }
        }
        buttons.clear()
        params.clear()
        instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val PREFERENCES_NAME = "floating_button_positions"
        private const val BUTTON_SIZE_DP = 34
        @Volatile var instance: OverlayControlsService? = null
            private set
    }
}
