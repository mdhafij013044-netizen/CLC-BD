package com.example.clcbd

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class FloatingCalcService : Service() {

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private var expression = ""
    private lateinit var historyStore: HistoryStore

    override fun onCreate() {
        super.onCreate()
        historyStore = HistoryStore(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        showFloatingCalculator()
    }

    private fun startForegroundNotification() {
        val channelId = "clc_bd_float_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "CLC-BD Floating Mode",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("CLC-BD মিনি মোড চালু আছে")
            .setContentText("অন্য অ্যাপের উপরে হিসাব করুন")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun showFloatingCalculator() {
        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#181A20"))
            cornerRadius = 36f
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(24, 20, 24, 24)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleTv = TextView(this).apply {
            text = "CLC-BD"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FF6B6B"))
            textSize = 16f
            setPadding(16, 4, 8, 4)
            setOnClickListener { stopSelf() }
        }

        header.addView(titleTv)
        header.addView(closeBtn)

        val exprTv = TextView(this).apply {
            text = "০"
            setTextColor(Color.parseColor("#E6EAF2"))
            textSize = 20f
            gravity = Gravity.END
            setPadding(8, 12, 8, 4)
        }

        val liveTv = TextView(this).apply {
            text = "= ০"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 14f
            gravity = Gravity.END
            setPadding(8, 0, 8, 12)
        }

        fun refreshDisplay() {
            val shown = if (expression.isEmpty()) "0" else expression
            exprTv.text = CalcEngine.toBanglaDigits(shown)
            val live = CalcEngine.evaluateLive(expression)
            liveTv.text = if (live != null) "= ${CalcEngine.toBanglaDigits(live)}" else ""
        }

        val grid = GridLayout(this).apply {
            columnCount = 4
        }

        val keys = listOf(
            "C", "⌫", "÷", "×",
            "7", "8", "9", "−",
            "4", "5", "6", "+",
            "1", "2", "3", "=",
            "0", ".", "(", ")"
        )

        keys.forEach { key ->
            val btn = Button(this).apply {
                text = if (key in listOf("0","1","2","3","4","5","6","7","8","9")) {
                    CalcEngine.toBanglaDigits(key)
                } else key
                textSize = 15f
                setTextColor(Color.WHITE)
                setBackgroundColor(
                    when (key) {
                        "C", "⌫" -> Color.parseColor("#B91C1C")
                        "=" -> Color.parseColor("#16A34A")
                        "+", "−", "×", "÷" -> Color.parseColor("#D97706")
                        else -> Color.parseColor("#2B2F3A")
                    }
                )
                val lp = GridLayout.LayoutParams().apply {
                    width = 132
                    height = 108
                    setMargins(6, 6, 6, 6)
                }
                layoutParams = lp
                setOnClickListener {
                    when (key) {
                        "C" -> expression = ""
                        "⌫" -> if (expression.isNotEmpty()) expression = expression.dropLast(1)
                        "=" -> {
                            val res = CalcEngine.evaluateLive(expression)
                            if (res != null) {
                                historyStore.add(expression, res)
                                expression = res
                            }
                        }
                        else -> expression += key
                    }
                    refreshDisplay()
                }
            }
            grid.addView(btn)
        }

        root.addView(header)
        root.addView(exprTv)
        root.addView(liveTv)
        root.addView(grid)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 220
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(root, params)
                    true
                }
                else -> false
            }
        }

        floatingView = root
        windowManager.addView(root, params)
        refreshDisplay()
    }

    override fun onDestroy() {
        floatingView?.let { windowManager.removeView(it) }
        floatingView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
