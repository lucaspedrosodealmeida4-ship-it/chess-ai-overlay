package com.chessoverlay

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var list: ListView
    private lateinit var apps: List<Pair<String, String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 14, 27)
        window.navigationBarColor = Color.rgb(9, 14, 27)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 20)
            setBackgroundColor(Color.rgb(9, 14, 27))
        }
        root.addView(TextView(this).apply {
            text = "♟  CHESS AI OVERLAY"
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "Escolha um aplicativo de xadrez para abrir. Depois, ative a bolha flutuante."
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(0, 12, 0, 18)
        })
        val permission = Button(this).apply {
            text = "1 · Permitir aparecer sobre outros apps"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else Toast.makeText(this@MainActivity, "Permissão já liberada.", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(permission)
        root.addView(TextView(this).apply {
            text = "2 · Selecione seu app de xadrez"
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(0, 22, 0, 10)
        })
        list = ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.DKGRAY)
            dividerHeight = 1
        }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val start = Button(this).apply {
            text = "3 · Abrir app e ativar bolha"
            setOnClickListener { launchSelected() }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        loadApps()
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val pkg = info.activityInfo.packageName
                if (pkg == packageName) null else pkg to info.loadLabel(packageManager).toString()
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, apps.map { it.second })
        list.choiceMode = ListView.CHOICE_MODE_SINGLE
        if (apps.isNotEmpty()) list.setItemChecked(0, true)
    }

    private fun launchSelected() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Libere a permissão de sobreposição primeiro.", Toast.LENGTH_LONG).show()
            return
        }
        val index = list.checkedItemPosition
        if (index < 0 || index >= apps.size) {
            Toast.makeText(this, "Selecione um aplicativo da lista.", Toast.LENGTH_SHORT).show()
            return
        }
        val pkg = apps[index].first
        getSharedPreferences("overlay", MODE_PRIVATE).edit().putString("selected_package", pkg).apply()
        val service = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            ?: Toast.makeText(this, "Não foi possível abrir esse aplicativo.", Toast.LENGTH_SHORT).show()
    }
}
