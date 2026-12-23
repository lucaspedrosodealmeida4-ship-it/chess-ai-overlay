package com.chessoverlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class ScannerActivity : Activity() {
    private val requestCode = 4102
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 40, 28, 24)
            setBackgroundColor(0xFF071225.toInt())
        }
        box.addView(TextView(this).apply {
            text = "♟  SCANNER DE TABULEIRO"
            textSize = 22f
            setTextColor(-1)
        })
        box.addView(TextView(this).apply {
            text = "O Android vai pedir autorização para capturar a tela. Depois, volte ao jogo para a captura."
            textSize = 15f
            setTextColor(0xFFB9C9E8.toInt())
            setPadding(0, 20, 0, 24)
        })
        box.addView(Button(this).apply {
            text = "AUTORIZAR E ESCANEAR"
            setOnClickListener {
                val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
            }
        })
        setContentView(box)
    }

    @Deprecated("Deprecated by Android; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        if (resultCode == RESULT_OK && data != null) {
            val service = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_CAPTURE_SCREEN
                putExtra(OverlayService.EXTRA_RESULT_CODE, resultCode)
                putExtra(OverlayService.EXTRA_RESULT_DATA, data)
            }
            startService(service)
            Toast.makeText(this, "Permissão recebida. A captura e o recorte do tabuleiro ainda precisam ser conectados.", Toast.LENGTH_LONG).show()
            finish()
        } else {
            finish()
        }
    }
}
