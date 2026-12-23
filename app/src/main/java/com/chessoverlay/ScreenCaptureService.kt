package com.chessoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager

/**
 * Continuous, user-authorized screen stream.
 * Frames are consumed in memory and never written as screenshots.
 * Chess-piece recognition and move analysis are separate, not implemented here.
 */
class ScreenCaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var stopped = false
    private var frameCount = 0L
    private var lastChangeAt = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            return START_NOT_STICKY
        }
        createChannel()
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Chess AI • Professor ao vivo")
                .setContentText("Captura contínua ativa; nenhum print é salvo.")
                .setOngoing(true).build()
        } else {
            Notification.Builder(this).setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Chess AI • Professor ao vivo").setOngoing(true).build()
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode == 0 || data == null) {
            stopCapture()
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopCapture() }
            }, handler)
            beginStream()
        } catch (_: Exception) {
            stopCapture()
        }
        return START_NOT_STICKY
    }

    private fun beginStream() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0) {
            stopCapture()
            return
        }
        reader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels,
            android.graphics.PixelFormat.RGBA_8888, 3)
        reader?.setOnImageAvailableListener({ source ->
            if (stopped) return@setOnImageAvailableListener
            var image: Image? = null
            try {
                image = source.acquireLatestImage()
                if (image != null) {
                    // Consume each newest frame in memory. No PNG/JPEG or screenshot file is created.
                    frameCount++
                    val now = System.currentTimeMillis()
                    if (now - lastChangeAt >= 1000) {
                        lastChangeAt = now
                        val update = Intent(ACTION_STREAM_STATUS).setPackage(packageName)
                            .putExtra(EXTRA_FRAME_COUNT, frameCount)
                        sendBroadcast(update)
                    }
                }
            } catch (_: Exception) {
                // Ignore a dropped frame; the next frame will be consumed.
            } finally {
                image?.close()
            }
        }, handler)

        display = projection?.createVirtualDisplay(
            "ChessLiveStream", metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, handler
        )
        if (display == null) stopCapture()
        else sendBroadcast(Intent(ACTION_STREAM_STATUS).setPackage(packageName).putExtra(EXTRA_ACTIVE, true))
    }

    private fun stopCapture() {
        if (stopped) return
        stopped = true
        runCatching { display?.release() }; display = null
        runCatching { reader?.setOnImageAvailableListener(null, null) }
        runCatching { reader?.close() }; reader = null
        runCatching { projection?.stop() }; projection = null
        sendBroadcast(Intent(ACTION_STREAM_STATUS).setPackage(packageName).putExtra(EXTRA_ACTIVE, false))
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Professor ao vivo", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onDestroy() { stopCapture(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        const val ACTION_STOP = "com.chessoverlay.STOP_LIVE_CAPTURE"
        const val ACTION_STREAM_STATUS = "com.chessoverlay.LIVE_STREAM_STATUS"
        const val EXTRA_ACTIVE = "active"
        const val EXTRA_FRAME_COUNT = "frame_count"
        private const val CHANNEL = "chess_capture"
        private const val NOTIFICATION_ID = 72
    }
}
