package com.chessoverlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream

class ScreenCaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: android.hardware.display.VirtualDisplay? = null
    private var finished = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Chess AI • Capturando tela")
                .setContentText("Captura iniciada com sua autorização.")
                .setOngoing(true).build()
        } else {
            Notification.Builder(this).setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("Chess AI • Capturando tela").setOngoing(true).build()
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode == 0 || data == null) {
            finishWithError("Autorização de captura inválida. Tente novamente.")
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { cleanup(); stopSelf() }
            }, handler)
            beginCapture()
        } catch (e: Exception) {
            finishWithError("Falha ao iniciar captura: ${e.message ?: "erro desconhecido"}")
        }
        return START_NOT_STICKY
    }

    private fun beginCapture() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        if (width <= 0 || height <= 0) {
            finishWithError("Não foi possível detectar o tamanho da tela.")
            return
        }

        reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 3)
        reader?.setOnImageAvailableListener({ source ->
            if (finished) return@setOnImageAvailableListener
            val image = try { source.acquireLatestImage() } catch (_: Exception) { null }
            if (image == null) return@setOnImageAvailableListener
            try {
                val plane = image.planes[0]
                val pixelStride = plane.pixelStride
                val rowPadding = plane.rowStride - pixelStride * width
                val paddedWidth = width + rowPadding / pixelStride
                val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                val bitmap = Bitmap.createBitmap(padded, 0, 0, width, height)
                padded.recycle()
                val file = File(cacheDir, "chess-screen.png")
                FileOutputStream(file).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("Não foi possível salvar a imagem.")
                    }
                }
                bitmap.recycle()
                finishWithImage(file.absolutePath)
            } catch (e: Exception) {
                finishWithError("Erro ao processar imagem: ${e.message ?: "falha desconhecida"}")
            } finally {
                image.close()
            }
        }, handler)

        display = projection?.createVirtualDisplay(
            "ChessScanner", width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, handler
        )
        if (display == null) finishWithError("O Android não conseguiu criar a tela virtual.")
        // Some devices deliver the first frame slowly; the listener waits for an actual frame.
        handler.postDelayed({
            if (!finished) finishWithError("A captura demorou demais. Tente novamente e mantenha a tela visível.")
        }, 5000)
    }

    private fun finishWithImage(path: String) {
        if (finished) return
        finished = true
        val preview = Intent(this, ScannerPreviewActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("capture_path", path)
        startActivity(preview)
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishWithError(message: String) {
        if (finished) return
        finished = true
        val preview = Intent(this, ScannerPreviewActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("capture_error", message)
        startActivity(preview)
        cleanup()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanup() {
        runCatching { display?.release() }; display = null
        runCatching { reader?.setOnImageAvailableListener(null, null) }
        runCatching { reader?.close() }; reader = null
        runCatching { projection?.stop() }; projection = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Captura de tela", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onDestroy() { cleanup(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        private const val CHANNEL = "chess_capture"
        private const val NOTIFICATION_ID = 72
    }
}
