package com.chessoverlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.animation.AlphaAnimation
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class ScannerActivity : Activity() {
    private val requestCode = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 40, 28, 24)
            setBackgroundColor(0xFF071225.toInt())
        }
        box.addView(TextView(this).apply {
            text = "♟  SCANNER DE TABULEIRO"
            textSize = 23f
            setTextColor(-1)
            gravity = Gravity.CENTER
        })
        box.addView(TextView(this).apply {
            text = "O Android vai pedir autorização para compartilhar a tela. A captura só começa depois da sua confirmação."
            textSize = 15f
            setTextColor(0xFFB9C9E8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 24)
        })
        box.addView(Button(this).apply {
            text = "AUTORIZAR E ESCANEAR"
            setOnClickListener {
                val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
            }
        }, LinearLayout.LayoutParams(-1, 58))
        setContentView(box)
        box.startAnimation(AlphaAnimation(0f, 1f).apply { duration = 400 })
    }

    @Deprecated("Deprecated by Android; retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        if (resultCode != RESULT_OK || data == null) {
            finish()
            return
        }
        val service = Intent(this, ScreenCaptureService::class.java)
            .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            .putExtra(ScreenCaptureService.EXTRA_DATA, data)
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            finish()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Não foi possível iniciar a captura: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
