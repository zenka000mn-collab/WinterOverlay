package com.winter.overlay

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusTv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#070B18"))
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "❄️ Зимний Экран"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        statusTv = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#BAE6FD"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 48)
        }

        val startBtn = Button(this).apply {
            text = "Запустить поверх рабочего стола"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0EA5E9"))
                cornerRadius = 36f
            }
            setPadding(36, 28, 36, 28)
            setOnClickListener { ensurePermissionAndStart() }
        }

        val stopBtn = Button(this).apply {
            text = "Остановить"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#334155"))
                cornerRadius = 36f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 }
            setPadding(48, 24, 48, 24)
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingControlService::class.java))
                statusTv.text = "Сервис остановлен"
            }
        }

        root.addView(title)
        root.addView(statusTv)
        root.addView(startBtn)
        root.addView(stopBtn)
        setContentView(root)

        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
        } else {
            statusTv.text = "Разрешение выдано. Можно запускать!"
        }
    }

    override fun onResume() {
        super.onResume()
        statusTv.text = if (Settings.canDrawOverlays(this)) {
            "Разрешение «Поверх других приложений» активно"
        } else {
            "Нужно разрешить показ поверх других приложений"
        }
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun ensurePermissionAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }
        val svc = Intent(this, FloatingControlService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(svc)
        } else {
            startService(svc)
        }
        statusTv.text = "Запущено! Можно свернуть приложение."
        moveTaskToBack(true)
    }
}
