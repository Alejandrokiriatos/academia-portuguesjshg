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
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Muestra tres controles circulares pequeños y semitransparentes.
 * Se pueden arrastrar y sus posiciones se guardan para la próxima vez.
 */
class OverlayControlsService : Service() {
    private lateinit var windowManager: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val buttons = mutableMapOf<Int, TextView>()
    private val params = mutableMapOf<Int, WindowManager.LayoutParams>()

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createButtons()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun createButtons() {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val size = dp(BUTTON_SIZE_DP)

        for (number in 1..3) {
            val button = TextView(this).apply {
                text = number.toString()
                textSize = 14f
                setTextColor(Color.argb(245, 255, 255, 255))
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = false
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(112, 25, 31, 42))
                    setStroke(dp(1), Color.argb(170, 230, 238, 248))
                }
                elevation = dp(4).toFloat()
            }

            val defaultCenterX = screenWidth - size / 2 - dp(14)
            val defaultCenterY = (screenHeight * (number / 4f)).roundToInt()
                .coerceIn(size / 2 + dp(8), screenHeight - size / 2 - dp(8))
            val centerX = preferences.getInt("button_${number}_cx", defaultCenterX)
                .coerceIn(size / 2, screenWidth - size / 2)
            val centerY = preferences.getInt("button_${number}_cy", defaultCenterY)
                .coerceIn(size / 2, screenHeight - size / 2)

            val layout = WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = centerX - size / 2
                y = centerY - size / 2
            }

            attachDragBehavior(number, button, layout, size, screenWidth, screenHeight)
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
        screenWidth: Int,
        screenHeight: Int
    ) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0

        button.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = layout.x
                    startY = layout.y
                    view.alpha = 0.78f
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layout.x = (startX + event.rawX - downRawX).roundToInt()
                        .coerceIn(0, screenWidth - size)
                    layout.y = (startY + event.rawY - downRawY).roundToInt()
                        .coerceIn(0, screenHeight - size)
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

    /**
     * Oculta brevemente el círculo para que el gesto de accesibilidad
     * llegue a la aplicación que está debajo y luego lo vuelve a mostrar.
     */
    fun performButtonTap(number: Int): Boolean {
        val button = buttons[number] ?: return false
        val layout = params[number] ?: return false
        val accessibility = VoiceAccessibilityService.instance ?: return false
        val centerX = layout.x + dp(BUTTON_SIZE_DP) / 2
        val centerY = layout.y + dp(BUTTON_SIZE_DP) / 2

        val originalFlags = layout.flags
        layout.flags = originalFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        windowManager.updateViewLayout(button, layout)
        handler.postDelayed({
            accessibility.tapAt(centerX.toFloat(), centerY.toFloat())
            handler.postDelayed({
                layout.flags = originalFlags
                if (button.isAttachedToWindow) windowManager.updateViewLayout(button, layout)
            }, 220)
        }, 60)
        return true
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        buttons.values.forEach { button ->
            try {
                windowManager.removeView(button)
            } catch (_: Exception) {
                // La vista pudo ser retirada por Android al cerrar la ventana.
            }
        }
        buttons.clear()
        params.clear()
        instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val PREFERENCES_NAME = "floating_button_positions"
        private const val BUTTON_SIZE_DP = 40

        @Volatile
        var instance: OverlayControlsService? = null
            private set
    }
}
