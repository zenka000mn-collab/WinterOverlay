package com.winter.overlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.util.TypedValue
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import java.util.UUID

class FloatingControlService : Service() {

    private lateinit var wm: WindowManager
    private var weatherView: WeatherOverlayView? = null
    private var controlsContainer: View? = null
    private var settingsContainer: View? = null
    private var paletteContainer: View? = null
    private val placedViews = mutableMapOf<String, View>()

    private val handler = Handler(Looper.getMainLooper())
    private val btnRefs = mutableMapOf<String, LinearLayout>()

    private val paletteItems = listOf(
        "🔴" to "Шар красн.",
        "🟡" to "Шар золот.",
        "🔵" to "Шар син.",
        "🎄" to "Ёлочка",
        "⭐" to "Звезда",
        "🔔" to "Колокол",
        "🎁" to "Подарок",
        "🎀" to "Мишура",
        "❄️" to "Снежинка",
        "🍭" to "Леденец"
    )

    override fun onCreate() {
        super.onCreate()
        OverlayState.load(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        showWeatherOverlay()
        showFloatingButtons()
        refreshDecorations()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        weatherView?.let { wm.removeView(it) }
        controlsContainer?.let { wm.removeView(it) }
        settingsContainer?.let { wm.removeView(it) }
        paletteContainer?.let { wm.removeView(it) }
        placedViews.values.forEach { try { wm.removeView(it) } catch (_: Exception) {} }
        placedViews.clear()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification() {
        val chId = "winter_overlay_channel"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "Зимний Экран", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
        val stopIntent = Intent(this, FloatingControlService::class.java).apply { action = "STOP" }
        val stopPi = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, chId)
            .setContentTitle("Зимний Экран работает")
            .setContentText("Снег и гирлянды поверх рабочего стола")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Выключить", stopPi)
            .setOngoing(true)
            .build()
        startForeground(101, notif)
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun roundedBg(color: Int, radiusDp: Int, strokeColor: Int = Color.argb(60, 255, 255, 255)): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), strokeColor)
        }

    private fun showWeatherOverlay() {
        val view = WeatherOverlayView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        weatherView = view
        wm.addView(view, lp)
    }

    private fun showFloatingButtons() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Color.argb(150, 15, 23, 42), 20)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val grid = GridLayout(this).apply {
            columnCount = 2
            rowCount = 2
        }
        val defs = listOf(
            Triple("snow", "❄️", "Снег"),
            Triple("rain", "🌧️", "Дождь"),
            Triple("sleet", "🌨️", "Снег+Дождь"),
            Triple("toys", "🎄", "Игрушки")
        )
        defs.forEach { (key, emoji, label) ->
            val btn = createSquareButton(key, emoji, label)
            val glp = GridLayout.LayoutParams().apply {
                width = dp(68)
                height = dp(68)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            btnRefs[key] = btn
            grid.addView(btn, glp)
        }
        root.addView(grid)
        updateButtonStyles()

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dp(12)
            y = dp(90)
        }
        controlsContainer = root
        wm.addView(root, lp)
    }

    private fun createSquareButton(key: String, emoji: String, label: String): LinearLayout {
        val btn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val icon = TextView(this).apply {
            text = emoji
            textSize = 22f
            gravity = Gravity.CENTER
        }
        val tv = TextView(this).apply {
            text = label
            textSize = 9.5f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        btn.addView(icon)
        btn.addView(tv)

        var longTriggered = false
        val holdRunnable = Runnable {
            longTriggered = true
            btn.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
            openSettingsDialog(key)
        }

        btn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    longTriggered = false
                    btn.animate().scaleX(0.92f).scaleY(0.92f).setDuration(1800).start()
                    handler.postDelayed(holdRunnable, 2000L)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(holdRunnable)
                    btn.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (event.action == MotionEvent.ACTION_UP && !longTriggered) {
                        toggleEffect(key)
                    }
                    true
                }
                else -> false
            }
        }
        return btn
    }

    private fun toggleEffect(key: String) {
        when (key) {
            "snow" -> OverlayState.snowEnabled = !OverlayState.snowEnabled
            "rain" -> OverlayState.rainEnabled = !OverlayState.rainEnabled
            "sleet" -> OverlayState.sleetEnabled = !OverlayState.sleetEnabled
            "toys" -> {
                OverlayState.toysEnabled = !OverlayState.toysEnabled
                if (!OverlayState.toysEnabled) closePalette()
                refreshDecorations()
            }
        }
        OverlayState.save(this)
        updateButtonStyles()
    }

    private fun updateButtonStyles() {
        val activeMap = mapOf(
            "snow" to (OverlayState.snowEnabled to Color.argb(190, 14, 116, 144)),
            "rain" to (OverlayState.rainEnabled to Color.argb(190, 30, 64, 175)),
            "sleet" to (OverlayState.sleetEnabled to Color.argb(190, 79, 70, 229)),
            "toys" to (OverlayState.toysEnabled to Color.argb(190, 190, 24, 93))
        )
        btnRefs.forEach { (k, btn) ->
            val (on, activeColor) = activeMap[k] ?: (false to Color.GRAY)
            btn.background = if (on) {
                roundedBg(activeColor, 16, Color.argb(210, 255, 255, 255))
            } else {
                roundedBg(Color.argb(130, 30, 41, 59), 16, Color.argb(65, 255, 255, 255))
            }
        }
    }

    private fun openSettingsDialog(key: String) {
        closeSettings()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Color.argb(238, 15, 23, 42), 20, Color.argb(90, 255, 255, 255))
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = when (key) {
                "snow" -> "❄️ Настройки снега"
                "rain" -> "🌧️ Настройки дождя"
                "sleet" -> "🌨️ Дождь и снег"
                else -> "🎄 Новогодние игрушки"
            }
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "×"
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(dp(10), 0, dp(4), 0)
            setOnClickListener { closeSettings() }
        }
        header.addView(title)
        header.addView(closeBtn)
        card.addView(header)

        if (key == "snow" || key == "rain" || key == "sleet") {
            val currentVal = when (key) {
                "snow" -> OverlayState.snowIntensity
                "rain" -> OverlayState.rainIntensity
                else -> OverlayState.sleetIntensity
            }
            val tvVal = TextView(this).apply {
                text = "Интенсивность: $currentVal%"
                textSize = 13f
                setTextColor(Color.parseColor("#BAE6FD"))
                setPadding(0, dp(12), 0, dp(4))
            }
            val seek = SeekBar(this).apply {
                max = 99
                progress = (currentVal - 1).coerceIn(0, 99)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = p + 1
                        tvVal.text = "Интенсивность: $v%"
                        when (key) {
                            "snow" -> OverlayState.snowIntensity = v
                            "rain" -> OverlayState.rainIntensity = v
                            else -> OverlayState.sleetIntensity = v
                        }
                        OverlayState.save(this@FloatingControlService)
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            card.addView(tvVal)
            card.addView(seek)

            if (key == "snow") {
                val swAcc = Switch(this).apply {
                    text = "Остановление снега"
                    setTextColor(Color.WHITE)
                    isChecked = OverlayState.snowAccumulate
                    setPadding(0, dp(12), 0, dp(6))
                    setOnCheckedChangeListener { _, checked ->
                        OverlayState.snowAccumulate = checked
                        OverlayState.save(this@FloatingControlService)
                    }
                }
                card.addView(swAcc)
            }

            val swFreeze = Switch(this).apply {
                text = "Замерзание (не тает)"
                setTextColor(Color.WHITE)
                isChecked = when (key) {
                    "snow" -> OverlayState.snowFreeze
                    "rain" -> OverlayState.rainFreeze
                    else -> OverlayState.sleetFreeze
                }
                setPadding(0, dp(8), 0, dp(4))
                setOnCheckedChangeListener { _, checked ->
                    when (key) {
                        "snow" -> OverlayState.snowFreeze = checked
                        "rain" -> OverlayState.rainFreeze = checked
                        else -> OverlayState.sleetFreeze = checked
                    }
                    OverlayState.save(this@FloatingControlService)
                }
            }
            card.addView(swFreeze)
        } else {
            val moveBtn = Button(this).apply {
                text = "✋ Перемещение (панель слева)"
                background = roundedBg(Color.parseColor("#F59E0B"), 14, Color.WHITE)
                setTextColor(Color.WHITE)
                setOnClickListener {
                    closeSettings()
                    OverlayState.toysEnabled = true
                    updateButtonStyles()
                    openLeftPalette()
                }
            }
            card.addView(moveBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) })
        }

        val lp = WindowManager.LayoutParams(
            dp(290),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        settingsContainer =
      
