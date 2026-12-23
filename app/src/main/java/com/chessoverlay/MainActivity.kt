package com.chessoverlay

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var list: ListView
    private lateinit var search: EditText
    private var allApps: List<Pair<String, String>> = emptyList()
    private var apps: List<Pair<String, String>> = emptyList()
    private var filteredApps: List<Pair<String, String>> = emptyList()
    private lateinit var adapter: AppAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 12, 25)
        window.navigationBarColor = Color.rgb(7, 12, 25)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 26, 22, 18)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7, 12, 25), Color.rgb(15, 28, 55)))
        }
        val title = TextView(this).apply {
            text = "♟  CHESS AI"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)
        root.addView(TextView(this).apply {
            text = "JOGOS DE XADREZ • DETECÇÃO AUTOMÁTICA"
            textSize = 12f
            letterSpacing = .16f
            setTextColor(Color.rgb(104, 164, 255))
            setPadding(2, 5, 0, 16)
        })
        search = EditText(this).apply {
            hint = "Buscar outro app instalado..."
            setSingleLine(true)
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(155, 169, 195))
            setPadding(16, 8, 16, 8)
            background = GradientDrawable().apply {
                setColor(Color.rgb(25, 39, 66)); cornerRadius = 18f
                setStroke(1, Color.rgb(57, 111, 210))
            }
        }
        root.addView(search, LinearLayout.LayoutParams(-1, 54))
        list = ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.rgb(37, 55, 83))
            dividerHeight = 1
            cacheColorHint = Color.TRANSPARENT
            selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        }
        adapter = AppAdapter()
        list.adapter = adapter
        list.choiceMode = ListView.CHOICE_MODE_SINGLE
        val empty = TextView(this).apply {
            text = "Nenhum jogo de xadrez encontrado instalado. Use a busca para localizar outro app."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(190, 205, 230))
            setPadding(24, 20, 24, 20)
        }
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        (root.getChildAt(root.childCount - 1) as? ListView)?.emptyView = empty
        root.addView(empty, LinearLayout.LayoutParams(-1, 0, 1f))
        val permission = makeButton("PERMITIR BOLHA FLUTUANTE")
        permission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else Toast.makeText(this, "Permissão já liberada.", Toast.LENGTH_SHORT).show()
        }
        root.addView(permission)
        val ai = makeButton("CONFIGURAR IA / API KEY")
        ai.setOnClickListener { showAiSettings() }
        root.addView(ai)
        val start = makeButton("ABRIR JOGO E ATIVAR BOLHA")
        start.setOnClickListener { launchSelected() }
        root.addView(start)
        setContentView(root)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filteredApps = if (q.isBlank()) apps else allApps.filter { it.second.lowercase().contains(q) || it.first.lowercase().contains(q) }
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        loadApps()
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(450).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun makeButton(label: String): Button = Button(this).apply {
        text = label
        textSize = 12f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(Color.rgb(31, 91, 190)); cornerRadius = 16f
        }
        setOnTouchListener { v, event ->
            if (event.action == android.view.MotionEvent.ACTION_DOWN) v.animate().scaleX(.97f).scaleY(.97f).setDuration(80).start()
            if (event.action == android.view.MotionEvent.ACTION_UP || event.action == android.view.MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            false
        }
        val p = LinearLayout.LayoutParams(-1, 52)
        p.topMargin = 8
        layoutParams = p
    }

    private fun showAiSettings() {
        val p = getSharedPreferences("ai_config", MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 8, 20, 4) }
        fun addField(label: String, value: String, secret: Boolean = false): EditText {
            box.addView(TextView(this).apply { text = label; setTextColor(Color.BLUE) })
            val e = EditText(this).apply { setSingleLine(true); setText(value); hint = label; setTextColor(Color.WHITE) }
            if (secret) e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            box.addView(e, LinearLayout.LayoutParams(-1, 50)); return e
        }
        val url = addField("URL da API (ex.: https://api.openai.com/v1)", p.getString("url", "https://api.openai.com/v1") ?: "")
        val model = addField("Modelo (ex.: gpt-4o-mini)", p.getString("model", "") ?: "")
        val key = addField("API Key", p.getString("key", "") ?: "", true)
        box.addView(TextView(this).apply { text = "Funciona com provedores compatíveis com o formato da API OpenAI. Outros provedores podem usar formatos diferentes. A chave é guardada localmente no aparelho."; setTextColor(Color.GRAY); textSize = 11f })
        AlertDialog.Builder(this).setTitle("CONFIGURAR INTELIGÊNCIA ARTIFICIAL")
            .setView(box).setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                p.edit().putString("url", url.text.toString().trim()).putString("model", model.text.toString().trim()).putString("key", key.text.toString().trim()).apply()
                Toast.makeText(this, "Configuração salva.", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        allApps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val pkg = info.activityInfo.packageName
                if (pkg == packageName) null else pkg to info.loadLabel(packageManager).toString()
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val chessTerms = listOf("chess", "xadrez", "lichess", "chess.com", "chessking", "droidfish", "chessable", "chesstempo", "magnus")
        apps = allApps.filter { item ->
            val searchable = (item.first + " " + item.second).lowercase()
            chessTerms.any { searchable.contains(it) }
        }
        filteredApps = apps
        adapter.notifyDataSetChanged()
    }

    private fun launchSelected() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Ative a permissão da bolha primeiro.", Toast.LENGTH_LONG).show()
            return
        }
        val index = list.checkedItemPosition
        if (index < 0 || index >= filteredApps.size) {
            Toast.makeText(this, "Escolha um jogo na lista.", Toast.LENGTH_SHORT).show()
            return
        }
        val pkg = filteredApps[index].first
        getSharedPreferences("overlay", MODE_PRIVATE).edit().putString("selected_package", pkg).apply()
        val service = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            ?: Toast.makeText(this, "Não foi possível abrir esse aplicativo.", Toast.LENGTH_SHORT).show()
    }

    private inner class AppAdapter : BaseAdapter() {
        override fun getCount() = filteredApps.size
        override fun getItem(position: Int) = filteredApps[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
            val item = getItem(position)
            val row = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 10, 12, 10)
                minimumHeight = 66
            }
            row.removeAllViews()
            val icon = ImageView(this@MainActivity).apply {
                setImageDrawable(packageManager.getApplicationIcon(item.first))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(icon, LinearLayout.LayoutParams(42, 42))
            val label = TextView(this@MainActivity).apply {
                text = item.second
                textSize = 15f
                setTextColor(Color.WHITE)
                setPadding(14, 0, 0, 0)
            }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            val check = TextView(this@MainActivity).apply {
                text = if (list.checkedItemPosition == position) "●" else "○"
                textSize = 19f
                setTextColor(Color.rgb(85, 157, 255))
            }
            row.addView(check)
            row.setOnClickListener {
                list.setItemChecked(position, true)
                adapter.notifyDataSetChanged()
                row.animate().translationX(5f).setDuration(90).withEndAction {
                    row.animate().translationX(0f).setDuration(110).start()
                }.start()
            }
            return row
        }
    }
}
