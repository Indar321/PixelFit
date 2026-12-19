@file:OptIn(ExperimentalMaterial3Api::class)

package com.pixelfit.app

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- storage ----------
fun prefs(c: Context) = c.getSharedPreferences("pf", Context.MODE_PRIVATE)

data class PL(val name: String, val ids: List<Long>)
data class H(val n: String, val s: Long, val e: Long)
data class Song(val id: Long, val title: String) {
    val uri: Uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
}

fun loadPL(c: Context): List<PL> =
    (prefs(c).getString("pl", "") ?: "").split(";;").filter { it.contains(":") }.map {
        val parts = it.split(":", limit = 2)
        PL(parts[0], parts[1].split(",").mapNotNull { s -> s.toLongOrNull() })
    }

fun savePL(c: Context, l: List<PL>) {
    prefs(c).edit().putString("pl", l.joinToString(";;") { it.name + ":" + it.ids.joinToString(",") }).apply()
}

fun loadHist(c: Context): List<H> =
    (prefs(c).getString("h", "") ?: "").lines().filter { it.count { ch -> ch == '|' } == 2 }.map {
        val p = it.split("|")
        H(p[0], p[1].toLong(), p[2].toLong())
    }.reversed()

fun saveHist(c: Context, n: String, s: Long, e: Long) {
    val old = prefs(c).getString("h", "") ?: ""
    prefs(c).edit().putString("h", old + n + "|" + s + "|" + e + "\n").apply()
}

fun songs(c: Context): List<Song> {
    val out = mutableListOf<Song>()
    try {
        c.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE),
            MediaStore.Audio.Media.IS_MUSIC + "!=0", null, MediaStore.Audio.Media.TITLE
        )?.use { while (it.moveToNext()) out.add(Song(it.getLong(0), it.getString(1) ?: "Song")) }
    } catch (e: Exception) {
    }
    return out
}

// ---------- music player ----------
object Player {
    private var mp: MediaPlayer? = null
    private var q: List<Song> = emptyList()
    private var i = 0
    var now by mutableStateOf("")

    fun start(c: Context, l: List<Song>, shuffle: Boolean) {
        if (l.isEmpty()) return
        q = if (shuffle) l.shuffled() else l
        i = 0
        go(c.applicationContext)
    }

    private fun go(c: Context) {
        mp?.release()
        mp = null
        val s = q[i]
        try {
            mp = MediaPlayer().apply {
                setDataSource(c, s.uri)
                setWakeMode(c, PowerManager.PARTIAL_WAKE_LOCK)
                setOnCompletionListener { i = (i + 1) % q.size; go(c) }
                prepare()
                start()
            }
            now = s.title
        } catch (e: Exception) {
            now = "Can't play: " + s.title
        }
    }

    fun stop() {
        mp?.release()
        mp = null
        now = ""
    }
}

fun startMusic(c: Context, mode: String, all: List<Song>, pls: List<PL>) {
    if (mode == "Spotify") {
        val link = prefs(c).getString("sp", "") ?: ""
        if (link.isNotBlank()) {
            try {
                c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
            }
        }
    } else if (mode == "Random") {
        Player.start(c, all, true)
    } else if (mode != "Off") {
        val ids = pls.firstOrNull { it.name == mode }?.ids ?: emptyList()
        Player.start(c, all.filter { it.id in ids }, true)
    }
}

// ---------- UI ----------
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFFFD166),
                    background = Color(0xFF14142B),
                    surface = Color(0xFF1F1F3D)
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App() }
            }
        }
    }
}

@Composable
fun App() {
    val c = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var open by remember { mutableStateOf<Ex?>(null) }
    var hist by remember { mutableStateOf(loadHist(c)) }
    var pls by remember { mutableStateOf(loadPL(c)) }
    var all by remember { mutableStateOf(listOf<Song>()) }
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) all = songs(c) }
    LaunchedEffect(Unit) { ask.launch(perm) }
    BackHandler(open != null) { open = null }

    Scaffold(bottomBar = {
        NavigationBar {
            listOf("🏋" to "Exercises", "🎵" to "Music", "📅" to "History").forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = tab == i,
                    onClick = { tab = i; open = null },
                    icon = { Text(t.first) },
                    label = { Text(t.second) }
                )
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).padding(12.dp)) {
            val e = open
            if (e != null) {
                Detail(e, pls, all, { hist = loadHist(c) }, { open = null })
            } else {
                when (tab) {
                    0 -> ExList { open = it }
                    1 -> MusicTab(all, pls) { pls = it; savePL(c, it) }
                    else -> HistTab(hist)
                }
            }
        }
    }
}

@Composable
fun Pixel(pose: Int, modifier: Modifier = Modifier) {
    var f by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(600); f = 1 - f } }
    Canvas(modifier) {
        val c = size.minDimension / 32f
        val ox = (size.width - 32 * c) / 2f
        val p = poses[pose][f]
        fun dot(x: Int, y: Int, w: Int, col: Color) = drawRect(col, Offset(ox + x * c, y * c), Size(w * c, w * c))
        fun line(a: Int, b: Int) {
            val x0 = p[a * 2]; val y0 = p[a * 2 + 1]; val x1 = p[b * 2]; val y1 = p[b * 2 + 1]
            val n = maxOf(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0), 1)
            for (i in 0..n) dot(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, 2, Color.White)
        }
        for (x in 0 until 32) dot(x, 31, 1, Color(0xFF555577))
        line(1, 2); line(1, 3); line(1, 4); line(2, 5); line(2, 6)
        dot(p[0] - 1, p[1] - 4, 3, Color(0xFFFFD166))
    }
}

@Composable
fun ExList(pick: (Ex) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("PIXELFIT", fontSize = 28.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary) }
        items(exs) { e ->
            Card(Modifier.fillMaxWidth().clickable { pick(e) }) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pixel(e.pose, Modifier.size(64.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(e.name, fontSize = 18.sp)
                        Text(e.group, color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun Detail(e: Ex, pls: List<PL>, all: List<Song>, onSaved: () -> Unit, onBack: () -> Unit) {
    val c = LocalContext.current
    var mode by remember { mutableStateOf("Off") }
    var start by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(0L) }
    LaunchedEffect(start) { while (start > 0) { now = System.currentTimeMillis(); delay(500) } }
    val fmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    val green = Color(0xFF06D6A0)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                TextButton(onClick = onBack) { Text("← Back") }
                Text(e.name, fontSize = 26.sp, color = MaterialTheme.colorScheme.primary)
                Text(e.group, color = Color.Gray)
            }
        }
        item { Pixel(e.pose, Modifier.fillMaxWidth().height(200.dp)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("How to do it", fontSize = 18.sp)
                Text(e.how)
                Text("Tip: " + e.tip, color = green)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Diet tip", fontSize = 18.sp)
                Text(diet[e.group] ?: "")
                Text("General tips only, not medical advice.", fontSize = 11.sp, color = Color.Gray)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Music for this exercise", fontSize = 18.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Off", "Random") + pls.map { it.name } + "Spotify") { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                if (Player.now.isNotEmpty()) Text("🎵 " + Player.now, color = green)
            }
        }
        item {
            if (start == 0L) {
                Button(
                    onClick = {
                        start = System.currentTimeMillis()
                        now = start
                        startMusic(c, mode, all, pls)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("▶ START") }
            } else {
                val el = (now - start) / 1000
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("%02d:%02d".format(el / 60, el % 60), fontSize = 44.sp, fontFamily = FontFamily.Monospace, color = green)
                    Text("Started at " + fmt.format(Date(start)))
                    Button(
                        onClick = {
                            saveHist(c, e.name, start, System.currentTimeMillis())
                            Player.stop()
                            start = 0L
                            onSaved()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("■ END") }
                }
            }
        }
    }
}

@Composable
fun MusicTab(all: List<Song>, pls: List<PL>, save: (List<PL>) -> Unit) {
    val c = LocalContext.current
    var name by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf(setOf<Long>()) }
    var sp by remember { mutableStateOf(prefs(c).getString("sp", "") ?: "") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MUSIC", fontSize = 28.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = sp,
                    onValueChange = { sp = it; prefs(c).edit().putString("sp", it).apply() },
                    label = { Text("Spotify playlist link") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Your playlists", fontSize = 18.sp)
                if (pls.isEmpty()) Text("None yet.", color = Color.Gray)
            }
        }
        items(pls) { p ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(p.name + " (" + p.ids.size + " songs)")
                TextButton(onClick = { save(pls - p) }) { Text("Delete") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("New playlist: tick songs below", fontSize = 18.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { v -> name = v.filter { ch -> ch != ':' && ch != ';' && ch != ',' } },
                    label = { Text("Playlist name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = {
                    if (name.isNotBlank() && sel.isNotEmpty()) {
                        save(pls + PL(name.trim(), sel.toList()))
                        name = ""
                        sel = emptySet()
                    }
                }) { Text("Save playlist (" + sel.size + " selected)") }
                if (all.isEmpty()) Text("No songs found. Allow the music permission and keep some songs on your phone.", color = Color.Gray)
            }
        }
        items(all) { s ->
            Row(
                Modifier.fillMaxWidth().clickable { sel = if (s.id in sel) sel - s.id else sel + s.id },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = s.id in sel, onCheckedChange = { on -> sel = if (on) sel + s.id else sel - s.id })
                Text(s.title, maxLines = 1)
            }
        }
    }
}

@Composable
fun HistTab(hist: List<H>) {
    val fmt = SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault())
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("HISTORY", fontSize = 28.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary) }
        if (hist.isEmpty()) item { Text("No workouts yet. Start one from the Exercises tab.", color = Color.Gray) }
        items(hist) { h ->
            val d = (h.e - h.s) / 1000
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(h.n, fontSize = 18.sp)
                    Text("Start: " + fmt.format(Date(h.s)))
                    Text("End:   " + fmt.format(Date(h.e)))
                    Text("Time:  %d min %02d sec".format(d / 60, d % 60), color = Color(0xFF06D6A0))
                }
            }
        }
    }
}
