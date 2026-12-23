package com.chessoverlay

import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class ScannerPreviewActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 16, 12, 12)
            setBackgroundColor(0xFF071225.toInt())
        }
        root.addView(TextView(this).apply {
            text = "CAPTURA DA TELA"
            textSize = 20f
            setTextColor(-1)
            setPadding(4, 8, 4, 12)
        })
        val error = intent.getStringExtra("capture_error")
        val path = intent.getStringExtra("capture_path")
        if (error != null) {
            root.addView(TextView(this).apply {
                text = error
                textSize = 15f
                setTextColor(0xFFFF8A80.toInt())
                gravity = Gravity.CENTER
                setPadding(16, 20, 16, 20)
            })
        } else if (path != null) {
            val image = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
            image.setImageBitmap(BitmapFactory.decodeFile(path))
            root.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
            root.addView(TextView(this).apply {
                text = "Captura concluída. O recorte do tabuleiro e o reconhecimento das peças ainda não estão implementados."
                textSize = 13f
                setTextColor(0xFFB9C9E8.toInt())
                setPadding(6, 12, 6, 8)
            })
        }
        setContentView(root)
    }
}
