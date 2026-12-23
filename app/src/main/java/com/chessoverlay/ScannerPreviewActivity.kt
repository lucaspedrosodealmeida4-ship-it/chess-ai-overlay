package com.chessoverlay

import android.app.Activity
import android.graphics.BitmapFactory
import android.os.Bundle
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
        val image = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        val path = intent.getStringExtra("capture_path")
        if (path != null) image.setImageBitmap(BitmapFactory.decodeFile(path))
        root.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = "A captura foi feita. O recorte automático do tabuleiro e o reconhecimento das peças ainda precisam ser adicionados."
            textSize = 13f
            setTextColor(0xFFB9C9E8.toInt())
            setPadding(6, 12, 6, 8)
        })
        setContentView(root)
    }
}
