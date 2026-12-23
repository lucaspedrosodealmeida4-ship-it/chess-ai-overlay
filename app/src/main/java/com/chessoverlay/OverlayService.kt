package com.chessoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private var arrowLayer: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private val channelId = "chess_overlay"

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(71, buildNotification())
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Chess AI Overlay", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId)
            .setContentTitle("Chess AI Overlay ativo")
            .setContentText("Toque na bolha para abrir os controles.")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(open).setOngoing(true).build()
        else Notification.Builder(this).setContentTitle("Chess AI Overlay ativo")
            .setSmallIcon(android.R.drawable.ic_menu_compass).setOngoing(true).build()
    }

    private fun params(width: Int, height: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(width, height,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 24; y = 220 }

    private fun showBubble() {
        if (bubble != null) return
        val view = TextView(this).apply {
            text = "♟"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(30, 91, 220))
                setStroke(3, Color.WHITE)
            }
            setOnClickListener { togglePanel() }
            setOnTouchListener(object : View.OnTouchListener {
                var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
                override fun onTouch(v: View, e: MotionEvent): Boolean {
                    val lp = v.layoutParams as WindowManager.LayoutParams
                    when (e.action) {
                        MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=lp.x; oy=lp.y; moved=false; return true }
                        MotionEvent.ACTION_MOVE -> {
                            if (kotlin.math.abs(e.rawX-sx)>8 || kotlin.math.abs(e.rawY-sy)>8) moved=true
                            lp.x=ox+(e.rawX-sx).toInt(); lp.y=oy+(e.rawY-sy).toInt()
                            wm.updateViewLayout(v, lp); return true
                        }
                        MotionEvent.ACTION_UP -> { if (!moved) v.performClick(); return true }
                    }
                    return false
                }
            })
        }
        bubble = view
        wm.addView(view, params(62, 62))
        val pulse = android.view.animation.ScaleAnimation(1f, 1.08f, 1f, 1.08f, 1, .5f, 1, .5f).apply { duration = 900; repeatMode = android.view.animation.Animation.REVERSE; repeatCount = android.view.animation.Animation.INFINITE }
        view.startAnimation(pulse)
    }

    private fun togglePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; return }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 14)
            background = GradientDrawable().apply {
                setColor(Color.rgb(14, 22, 42)); cornerRadius = 24f; setStroke(2, Color.rgb(55, 111, 240))
            }
        }
        box.addView(TextView(this).apply {
            text = "CHESS AI  ·  CONTROLES"
            setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 10)
        })
        addAction(box, "●  Iniciar professor ao vivo", null) { startActivity(Intent(this, ScannerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        addAction(box, "■  Parar captura ao vivo", null) {
            val stop = Intent(this, ScreenCaptureService::class.java).setAction(ScreenCaptureService.ACTION_STOP)
            startService(stop)
            Toast.makeText(this, "Captura ao vivo encerrada.", Toast.LENGTH_SHORT).show()
        }
        addAction(box, "⌗  Scanner (captura ao vivo)", null) { startActivity(Intent(this, ScannerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        addAction(box, "➜  Desenhar seta", null) { startArrowMode() }
        addAction(box, "▣  Corrigir peças", "A identificação e correção das peças ainda estão em desenvolvimento.")
        addAction(box, "×  Fechar controles", null) { togglePanel() }
        val lp = params(260, WindowManager.LayoutParams.WRAP_CONTENT).apply { x = 94; y = 220 }
        panel = box
        wm.addView(box, lp)
    }


    private fun startArrowMode() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        arrowLayer?.let { runCatching { wm.removeView(it) } }
        val drawing = object : View(this) {
            private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(35, 135, 255)
                strokeWidth = 12f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x66358BFF
                style = Paint.Style.FILL
            }
            private var sx = 0f
            private var sy = 0f
            private var ex = 0f
            private var ey = 0f
            private var active = false
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                if (sx == 0f && sy == 0f && ex == 0f && ey == 0f) return
                canvas.drawCircle(ex, ey, 27f, fill)
                canvas.drawLine(sx, sy, ex, ey, line)
                val angle = kotlin.math.atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                val head = 34f
                val path = Path().apply {
                    moveTo(ex, ey)
                    lineTo((ex - head * kotlin.math.cos(angle - 0.55)).toFloat(), (ey - head * kotlin.math.sin(angle - 0.55)).toFloat())
                    moveTo(ex, ey)
                    lineTo((ex - head * kotlin.math.cos(angle + 0.55)).toFloat(), (ey - head * kotlin.math.sin(angle + 0.55)).toFloat())
                }
                canvas.drawPath(path, line)
            }
            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        sx = event.x; sy = event.y; ex = sx; ey = sy
                        active = true; invalidate(); return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        ex = event.x; ey = event.y; invalidate(); return true
                    }
                    MotionEvent.ACTION_UP -> {
                        ex = event.x; ey = event.y; active = false; invalidate()
                        Toast.makeText(this@OverlayService, "Seta azul desenhada.", Toast.LENGTH_SHORT).show()
                        handler.postDelayed({
                            arrowLayer?.let { runCatching { wm.removeView(it) } }
                            arrowLayer = null
                        }, 3500)
                        return true
                    }
                }
                return true
            }
        }
        arrowLayer = drawing
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(drawing, lp)
        Toast.makeText(this, "Arraste da peça até a casa de destino. A seta some após 3,5 segundos.", Toast.LENGTH_LONG).show()
    }

    private fun addAction(parent: LinearLayout, label: String, message: String?, action: (() -> Unit)? = null) {
        val item = TextView(this).apply {
            text = label; textSize = 15f; setTextColor(Color.WHITE)
            setPadding(8, 13, 8, 13)
            setOnClickListener {
                if (action != null) action()
                else Toast.makeText(this@OverlayService, message, Toast.LENGTH_LONG).show()
            }
        }
        parent.addView(item)
        item.alpha = 0f
        item.animate().alpha(1f).setDuration(260).start()
    }

    override fun onDestroy() {
        panel?.let { runCatching { wm.removeView(it) } }; panel = null
        bubble?.let { runCatching { wm.removeView(it) } }; bubble = null
        arrowLayer?.let { runCatching { wm.removeView(it) } }; arrowLayer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
