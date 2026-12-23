package com.chessoverlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.animation.AlphaAnimation
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class ScannerActivity : Activity() {
    private val requestCode = 4102
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 40, 28, 24)
            setBackgroundColor(0xFF071225.toInt())
        }
        val heading = TextView(this).apply {
            text = "♟  SCANNER DE TABULEIRO"
            textSize = 23f
            setTextColor(-1)
            gravity = Gravity.CENTER
        }
        box.addView(heading)
        box.addView(TextView(this).apply {
            text = "Autorize a captura de tela do Android. A imagem será processada localmente nesta etapa."
            textSize = 15f
            setTextColor(0xFFB9C9E8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 24)
        })
        val button = Button(this).apply {
            text = "AUTORIZAR E ESCANEAR"
            setOnClickListener {
                val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
            }
        }
        box.addView(button, LinearLayout.LayoutParams(-1, 58))
        setContentView(box)
        val fade = AlphaAnimation(0f, 1f).apply { duration = 450 }
        box.startAnimation(fade)
    }

    @Deprecated("Deprecated by Android; retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Captura cancelada.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = manager.getMediaProjection(resultCode, data)
            captureOneFrame(projection)
        } catch (e: Exception) {
            Toast.makeText(this, "Erro ao iniciar scanner: ${e.message}", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun captureOneFrame(projection: MediaProjection) {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val reader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, android.graphics.PixelFormat.RGBA_8888, 2)
        val display = projection.createVirtualDisplay(
            "ChessScanner", metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, handler
        )
        handler.postDelayed({
            try {
                val image = reader.acquireLatestImage()
                if (image == null) {
                    Toast.makeText(this, "Não foi possível obter a imagem. Tente novamente.", Toast.LENGTH_LONG).show()
                } else {
                    val plane = image.planes[0]
                    val pixelStride = plane.pixelStride
                    val rowPadding = plane.rowStride - pixelStride * metrics.widthPixels
                    val padded = Bitmap.createBitmap(metrics.widthPixels + rowPadding / pixelStride, metrics.heightPixels, Bitmap.Config.ARGB_8888)
                    padded.copyPixelsFromBuffer(plane.buffer)
                    val bitmap = Bitmap.createBitmap(padded, 0, 0, metrics.widthPixels, metrics.heightPixels)
                    val file = File(cacheDir, "chess-screen.png")
                    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    startActivity(Intent(this, ScannerPreviewActivity::class.java).putExtra("capture_path", file.absolutePath))
                    padded.recycle()
                    bitmap.recycle()
                    image.close()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Erro ao salvar captura: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                display.release()
                reader.close()
                projection.stop()
                finish()
            }
        }, 800)
    }
}
