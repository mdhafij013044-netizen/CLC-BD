package com.example.clcbd

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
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
import androidx.core.content.res.ResourcesCompat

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
            .setContentText("টেনে যেকোনো দিকে নিন, নিচের কোণায় ধরে ছোট-বড় করুন")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun loadAppTypeface(isBangla: Boolean): Typeface {
        val candidates = if (isBangla) {
            listOf("hind_siliguri_semibold", "noto_sans_bengali_semibold", "tiro_bangla", "bornomala_bold")
        } else {
            listOf("inter_semibold", "poppins_semibold", "roboto_medium")
        }
        for (name in candidates) {
            val id = resources.getIdentifier(name, "font", packageName)
            if (id != 0) {
                try {
                    ResourcesCompat.getFont(this, id)?.let { return it }
                } catch (_: Exception) {
                }
            }
        }
        return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private fun showFloatingCalculator() {
        var isBangla = historyStore.isBangla()
        var typeface = loadAppTypeface(isBangla)
        var scaleFactor = 1.0f

        fun fmt(s: String) = if (isBangla) CalcEngine.toBanglaDigits(s) else CalcEngine.toEnglishDigits(s)

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#141236"))
            cornerRadius = 36f
            setStroke(2, Color.parseColor("#3B358C"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(22, 18, 22, 18)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 2, 4, 8)
        }

        val titleTv = TextView(this).apply {
            text = "CLC_BD"
            setTextColor(Color.WHITE)
            textSize = 14f
            this.typeface = typeface
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val langBtn = TextView(this).apply {
            text = if (isBangla) "বাং/EN" else "EN/বাং"
            setTextColor(Color.WHITE)
            textSize = 11f
            this.typeface = typeface
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3329A8"))
                cornerRadius = 24f
            }
            setPadding(16, 6, 16, 6)
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 15f
            this.typeface = typeface
            setPadding(16, 4, 6, 4)
            setOnClickListener { stopSelf() }
        }

        header.addView(titleTv)
        header.addView(langBtn)
        header.addView(closeBtn)

        val displayBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1A2E"))
                cornerRadius = 24f
            }
            setPadding(16, 10, 16, 10)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = 10
            layoutParams = lp
        }

        val exprTv = TextView(this).apply {
            text = fmt("0")
            setTextColor(Color.WHITE)
            textSize = 22f
            this.typeface = typeface
            gravity = Gravity.END
        }

        val liveTv = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#A5B4FC"))
            textSize = 14f
            this.typeface = typeface
            gravity = Gravity.END
        }

        displayBox.addView(exprTv)
        displayBox.addView(liveTv)

        val grid = GridLayout(this).apply {
            columnCount = 4
        }

        val keys = listOf(
            "AC", "⌫", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "−",
            "1", "2", "3", "+",
            "00", "0", ".", "="
        )

        val buttons = mutableListOf<Pair<String, Button>>()

        fun applyKeyStyles() {
            buttons.forEach { (key, btn) ->
                val isDigit = key in listOf("00", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9")
                btn.text = if (isDigit) fmt(key) else key
                btn.typeface = typeface
                btn.textSize = (14f * scaleFactor).coerceIn(11f, 22f)
                btn.setTextColor(
                    when (key) {
                        "=" -> Color.WHITE
                        "AC" -> Color.parseColor("#FECACA")
                        else -> Color.WHITE
                    }
                )
                btn.background = GradientDrawable().apply {
                    cornerRadius = 22f * scaleFactor
                    setColor(
                        when (key) {
                            "=" -> Color.parseColor("#7C3AED")
                            "AC" -> Color.parseColor("#991B1B")
                            "+/-", "%", "÷", "×", "−", "+" -> Color.parseColor("#312E81")
                            else -> Color.parseColor("#2A2678")
                        }
                    )
                }
                val lp = GridLayout.LayoutParams().apply {
                    width = (128 * scaleFactor).toInt().coerceIn(88, 220)
                    height = (96 * scaleFactor).toInt().coerceIn(68, 170)
                    val m = (5 * scaleFactor).toInt().coerceIn(3, 12)
                    setMargins(m, m, m, m)
                }
                btn.layoutParams = lp
            }
            exprTv.textSize = (22f * scaleFactor).coerceIn(16f, 36f)
            liveTv.textSize = (14f * scaleFactor).coerceIn(11f, 24f)
            titleTv.typeface = typeface
            langBtn.typeface = typeface
            exprTv.typeface = typeface
            liveTv.typeface = typeface
        }

        fun refreshDisplay() {
            val shown = if (expression.isEmpty()) "0" else expression
            exprTv.text = fmt(shown)
            val live = CalcEngine.evaluateLive(expression)
            liveTv.text = if (live != null) "= ${fmt(live)}" else ""
        }

        keys.forEach { key ->
            val btn = Button(this).apply {
                setOnClickListener {
                    when (key) {
                        "AC" -> expression = ""
                        "⌫" -> if (expression.isNotEmpty()) expression = expression.dropLast(1)
                        "00" -> expression += "00"
                        "+/-" -> expression = CalcEngine.toggleSign(expression)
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
            buttons.add(key to btn)
            grid.addView(btn)
        }

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(4, 8, 2, 0)
        }

        val resizeHandle = TextView(this).apply {
            text = "⤢ রিসাইজ"
            setTextColor(Color.parseColor("#C4B5FD"))
            textSize = 12f
            this.typeface = typeface
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#242066"))
                cornerRadius = 18f
            }
            setPadding(16, 8, 16, 8)
        }
        footer.addView(resizeHandle)

        root.addView(header)
        root.addView(displayBox)
        root.addView(grid)
        root.addView(footer)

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
            x = 60
            y = 180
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
                    params.x = (initialX + (event.rawX - initialTouchX).toInt()).coerceAtLeast(0)
                    params.y = (initialY + (event.rawY - initialTouchY).toInt()).coerceAtLeast(0)
                    windowManager.updateViewLayout(root, params)
                    true
                }
                else -> false
            }
        }

        var resizeStartX = 0f
        var resizeStartScale = 1.0f

        resizeHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    resizeStartX = event.rawX
                    resizeStartScale = scaleFactor
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = (event.rawX - resizeStartX) / 220f
                    scaleFactor = (resizeStartScale + delta).coerceIn(0.68f, 1.55f)
                    applyKeyStyles()
                    windowManager.updateViewLayout(root, params)
                    true
                }
                else -> false
            }
        }

        langBtn.setOnClickListener {
            isBangla = !isBangla
            historyStore.setBangla(isBangla)
            typeface = loadAppTypeface(isBangla)
            langBtn.text = if (isBangla) "বাং/EN" else "EN/বাং"
            applyKeyStyles()
            refreshDisplay()
        }

        floatingView = root
        windowManager.addView(root, params)
        applyKeyStyles()
        refreshDisplay()
    }

    override fun onDestroy() {
        floatingView?.let { windowManager.removeView(it) }
        floatingView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
