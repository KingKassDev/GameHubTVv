package com.kaique.gamehubtv

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private val games = mutableListOf<Game>()
    private lateinit var grid: RecyclerView
    private lateinit var adapter: GameAdapter
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("gamehub", MODE_PRIVATE) }
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("folder", uri.toString()).apply()
            scanFolder(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        val saved = prefs.getString("folder", null)
        if (saved != null) scanFolder(Uri.parse(saved))
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 22, 28, 20)
            setBackgroundColor(0xFF10131A.toInt())
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "GAMEHUB"; textSize = 28f; setTextColor(0xFFFFFFFF.toInt())
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val add = Button(this).apply {
            text = "Adicionar pasta de jogos"
            setOnClickListener { folderPicker.launch(null) }
        }
        val search = Button(this).apply {
            text = "Pesquisar capas"
            setOnClickListener { fetchCovers() }
        }
        header.addView(add); header.addView(search)
        root.addView(header)
        status = TextView(this).apply {
            text = "Selecione uma pasta com ROMs. Use o controle remoto para navegar."
            textSize = 16f; setTextColor(0xFFB9C5D5.toInt()); setPadding(0, 12, 0, 12)
        }
        root.addView(status)
        grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 5)
            isFocusable = true
        }
        adapter = GameAdapter(games) { game -> launchGame(game) }
        grid.adapter = adapter
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun scanFolder(tree: Uri) {
        games.clear()
        val rootDoc = androidx.documentfile.provider.DocumentFile.fromTreeUri(this, tree)
        if (rootDoc == null) {
            status.text = "Não foi possível abrir a pasta selecionada."
            return
        }
        val allowed = setOf("nes","sfc","smc","gb","gbc","gba","n64","z64","nds","3ds","iso","cso","pbp","bin","cue","chd","zip","7z")
        fun walk(doc: androidx.documentfile.provider.DocumentFile) {
            doc.listFiles().forEach { f ->
                if (f.isDirectory) walk(f)
                else {
                    val ext = f.name?.substringAfterLast('.', "")?.lowercase() ?: ""
                    if (ext in allowed) {
                        val name = f.name?.substringBeforeLast('.') ?: "Jogo"
                        games.add(Game(name, f.uri.toString(), systemFor(ext), ext))
                    }
                }
            }
        }
        walk(rootDoc)
        games.sortBy { it.title.lowercase() }
        adapter.notifyDataSetChanged()
        status.text = "${games.size} jogos encontrados • ${rootDoc.name ?: "Pasta selecionada"}"
    }

    private fun systemFor(ext: String) = when (ext) {
        "nes" -> "NES"; "sfc","smc" -> "SNES"; "gb" -> "Game Boy"; "gbc" -> "Game Boy Color"
        "gba" -> "Game Boy Advance"; "n64","z64" -> "Nintendo 64"; "nds" -> "Nintendo DS"
        "3ds" -> "Nintendo 3DS"; "iso","cso" -> "PSP / Disco"; "pbp" -> "PlayStation"
        "bin","cue","chd" -> "PlayStation"; else -> "Arquivo / Retro"
    }

    private fun fetchCovers() {
        if (games.isEmpty()) { status.text = "Adicione uma pasta de jogos primeiro."; return }
        status.text = "Pesquisando capas… (serviço online demonstrativo)"
        thread {
            val client = OkHttpClient()
            var count = 0
            games.forEach { game ->
                try {
                    // Open-source Libretro thumbnail repository; title matching varies by ROM naming.
                    val safe = URLEncoder.encode(game.title, "UTF-8").replace("+", "%20")
                    val systems = mapOf("NES" to "Nintendo - Nintendo Entertainment System",
                        "SNES" to "Nintendo - Super Nintendo Entertainment System",
                        "Game Boy" to "Nintendo - Game Boy", "Game Boy Color" to "Nintendo - Game Boy Color",
                        "Game Boy Advance" to "Nintendo - Game Boy Advance", "Nintendo 64" to "Nintendo - Nintendo 64")
                    val sys = systems[game.system]
                    if (sys != null) {
                        val url = "https://raw.githubusercontent.com/libretro-thumbnails/${
                            URLEncoder.encode(sys, "UTF-8").replace("+", "%20")
                        }/master/Named_Boxarts/$safe.png"
                        val req = Request.Builder().url(url).head().build()
                        client.newCall(req).execute().use { if (it.isSuccessful) { game.coverUrl = url; count++ } }
                    }
                } catch (_: Exception) {}
            }
            runOnUiThread {
                adapter.notifyDataSetChanged()
                status.text = "Pesquisa concluída: $count capas encontradas. Confira os nomes dos arquivos."
            }
        }
    }

    private fun launchGame(game: Game) {
        val packageName = game.emulatorPackage ?: prefs.getString("emu_${game.system}", null) ?: emulatorFor(game.system)
        val intent = packageName?.let { packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) {
            Toast.makeText(this, "Instale/ configure um emulador para ${game.system}.", Toast.LENGTH_LONG).show()
            showEmulatorChooser(game)
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.data = Uri.parse(game.uri)
        intent.type = "application/octet-stream"
        try { startActivity(intent) } catch (_: Exception) {
            Toast.makeText(this, "Este emulador não aceita abertura direta de ROM. Configure-o no próprio emulador.", Toast.LENGTH_LONG).show()
        }
    }

    private fun emulatorFor(system: String): String? = when (system) {
        "PSP / Disco" -> "org.ppsspp.ppsspp"
        "PlayStation" -> "com.github.stenzek.duckstation"
        "Nintendo 64" -> "org.mupen64plusae.v3.fzurita"
        else -> null
    }

    private fun showEmulatorChooser(game: Game) {
        val input = EditText(this).apply { hint = "Nome do pacote do emulador"; setSingleLine() }
        AlertDialog.Builder(this).setTitle("Associar emulador • ${game.system}")
            .setMessage("Informe o package ID do emulador instalado. Ex.: org.ppsspp.ppsspp")
            .setView(input).setPositiveButton("Salvar") { _, _ ->
                game.emulatorPackage = input.text.toString().trim()
                adapter.notifyDataSetChanged()
                prefs.edit().putString("emu_${game.system}", game.emulatorPackage).apply()
            }.setNegativeButton("Cancelar", null).show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MENU -> { folderPicker.launch(null); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
