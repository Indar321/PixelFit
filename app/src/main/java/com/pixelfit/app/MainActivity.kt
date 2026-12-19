@file:OptIn(ExperimentalMaterial3Api::class)
package com.pixelfit.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF101311)
private val Panel = Color(0xFF1C211E)
private val Cream = Color(0xFFF3F0E5)
private val Mint = Color(0xFFB9F36A)
private val Orange = Color(0xFFFF7048)
private val Muted = Color(0xFFA6ADA5)

object Player {
    private var mp: MediaPlayer? = null
    private var queue: List<Song> = emptyList()
    private var index = 0
    var now by mutableStateOf("")
    var current by mutableStateOf<Song?>(null)
    var playing by mutableStateOf(false)
    fun pause() { mp?.pause(); playing = false }
    fun resume() { mp?.start(); playing = true }
    fun next(c: Context) { if (queue.isNotEmpty()) { index = (index + 1) % queue.size; playNext(c.applicationContext) } }
    fun previous(c: Context) { if (queue.isNotEmpty()) { index = (index - 1 + queue.size) % queue.size; playNext(c.applicationContext) } }
    fun start(c: Context, list: List<Song>, shuffle: Boolean) {
        if (list.isEmpty()) return
        queue = if (shuffle) list.shuffled() else list
        index = 0
        playNext(c.applicationContext)
    }
    private fun playNext(c: Context) {
        mp?.release()
        mp = null
        val song = queue[index]
        try {
            mp = MediaPlayer().apply {
                setDataSource(c, song.uri)
                setWakeMode(c, PowerManager.PARTIAL_WAKE_LOCK)
                setOnCompletionListener { index = (index + 1) % queue.size; playNext(c) }
                prepare()
                start()
            }
            now = song.title
            current = song
            playing = true
        } catch (_: Exception) { now = "Can't play: " + song.title }
    }
    fun stop() { mp?.release(); mp = null; now = ""; current = null; playing = false }
}

fun startMusic(c: Context, mode: String, all: List<Song>, playlists: List<PL>) {
    if (mode == "Spotify") {
        val link = prefs(c).getString("sp", "") ?: ""
        if (link.isNotBlank()) try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
    } else if (mode == "Random") Player.start(c, all, true)
    else if (mode != "Off") {
        val ids = playlists.firstOrNull { it.name == mode }?.ids ?: emptyList()
        Player.start(c, all.filter { it.id in ids }, true)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Mint, secondary = Orange, background = Ink, surface = Panel,
                onPrimary = Ink, onBackground = Cream, onSurface = Cream
            )) { Surface(Modifier.fillMaxSize(), color = Ink) { App() } }
        }
    }
}

@Composable
fun App() {
    val c = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Ex?>(null) }
    var history by remember { mutableStateOf(loadHist(c)) }
    var playlists by remember { mutableStateOf(loadPL(c)) }
    var localSongs by remember { mutableStateOf(emptyList<Song>()) }
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) localSongs = songs(c) }
    LaunchedEffect(Unit) { request.launch(permission) }
    BackHandler(selected != null) { selected = null }
    Scaffold(containerColor = Ink, bottomBar = {
        NavigationBar(containerColor = Color(0xFF171B18)) {
            val labels = listOf("Home", "Explore", "Music", "Trends", "History", "Profile")
            val symbols = listOf("⌂", "▦", "♫", "↗", "▤", "●")
            labels.forEachIndexed { i, label ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i; selected = null },
                    icon = { Text(symbols[i], fontSize = 19.sp) }, label = { Text(label, fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, selectedTextColor = Mint,
                        indicatorColor = Color(0xFF303A2B), unselectedIconColor = Muted, unselectedTextColor = Muted))
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val ex = selected
            if (ex != null) WorkoutDetail(ex, playlists, localSongs, { history = loadHist(c) }, { selected = null })
            else when (tab) {
                0 -> Dashboard(history, { tab = 1 }, { tab = 2 }, { tab = 3 }, { selected = it })
                1 -> ExerciseLibrary { selected = it }
                2 -> MusicScreen(localSongs, { request.launch(permission); localSongs = songs(c) })
                3 -> Trends(history)
                4 -> HistoryScreen(history, { id -> deleteHist(c, id); history = loadHist(c) },
                    { item -> updateHist(c, item); history = loadHist(c) })
                else -> ProfileScreen()
            }
        }
    }
}

@Composable
fun Header(kicker: String, title: String, subtitle: String = "") {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(kicker.uppercase(), color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Text(title, color = Cream, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 32.sp)
        if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
fun Section(title: String, action: String = "", click: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Cream, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action.isNotBlank()) TextButton(onClick = click) { Text(action, color = Mint) }
    }
}

@Composable
fun Metric(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Cream, fontSize = 21.sp, fontWeight = FontWeight.Black)
            Text(note, color = Mint, fontSize = 10.sp)
        }
    }
}

@Composable
fun Ring(value: Float, main: String, label: String) {
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color(0xFFD9DECF), -90f, 360f, false, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
            drawArc(Color(0xFF1B9D7A), -90f, 360f * value.coerceIn(0f, 1f), false, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, color = Cream, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun Dashboard(history: List<H>, explore: () -> Unit, trends: () -> Unit, historyClick: () -> Unit, pick: (Ex) -> Unit) {
    val c = LocalContext.current
    val name = prefs(c).getString("profile_name", "")?.ifBlank { "Athlete" } ?: "Athlete"
    val mins = history.sumOf { ((it.e - it.s).coerceAtLeast(0L) / 60000L) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PIXELFIT / TRAINING CLUB", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Hey, " + name + ".", color = Cream, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Ready to move today?", color = Muted, fontSize = 13.sp)
                }
                Surface(color = Mint, shape = RoundedCornerShape(50)) {
                    Text(name.take(1).uppercase(), color = Ink, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 17.dp, vertical = 13.dp))
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Cream), shape = RoundedCornerShape(24.dp)) {
                Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("YOUR FITNESS ERA", color = Color(0xFF536052), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Text("SHOW UP.\nGET STRONGER.", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp)
                        Text("Small sessions. Real momentum.", color = Color(0xFF59645B), fontSize = 11.sp)
                        Button(onClick = explore, colors = ButtonDefaults.buttonColors(containerColor = Orange), shape = RoundedCornerShape(12.dp)) {
                            Text("FIND A WORKOUT ↗", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Ring((history.size / 5f), history.size.toString(), "SESSIONS")
                }
            }
        }
        item {
            Section("TODAY AT A GLANCE", "VIEW TRENDS", trends)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("SESSIONS", history.size.toString(), "logged", Modifier.weight(1f))
                Metric("ACTIVE TIME", mins.toString() + "m", "all time", Modifier.weight(1f))
                Metric("ACTIVITIES", history.map { it.category }.distinct().size.toString(), "explored", Modifier.weight(1f))
            }
        }
        item {
            Section("QUICK START", "ALL ACTIVITIES", explore)
            val quick = listOf("Gym", "Yoga", "Regular Exercise", "Sports", "Zumba")
            quick.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { category ->
                        Card(Modifier.weight(1f).clickable { pick(exs.first { it.category == category }) },
                            colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                Text(category.uppercase(), color = Cream, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                Text("Explore activities  ↗", color = Orange, fontSize = 10.sp)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item {
            Section("RECENT SESSIONS", "SEE HISTORY", historyClick)
            if (history.isEmpty()) Text("Your first workout is waiting. Pick an activity and start your streak.", color = Muted, fontSize = 13.sp)
            history.take(3).forEach { h ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("✓", color = Mint, fontSize = 20.sp)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(h.n, color = Cream, fontWeight = FontWeight.Bold)
                        Text(h.category + " • " + SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(h.s)), color = Muted, fontSize = 11.sp)
                    }
                    Text(((h.e - h.s).coerceAtLeast(0L) / 60000L).toString() + " min", color = Mint, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun Pixel(pose: Int, modifier: Modifier = Modifier) {
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(pose) { while (true) { delay(450); frame = 1 - frame } }
    Canvas(modifier) {
        val cell = size.minDimension / 32f
        val ox = (size.width - 32 * cell) / 2f
        val p = poses[pose.coerceIn(poses.indices)][frame]
        fun dot(x: Int, y: Int, w: Int, color: Color) {
            drawRect(color, Offset(ox + x * cell, y * cell), Size(w * cell, w * cell))
        }
        fun line(a: Int, b: Int) {
            val x0 = p[a * 2]; val y0 = p[a * 2 + 1]; val x1 = p[b * 2]; val y1 = p[b * 2 + 1]
            val n = maxOf(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0), 1)
            for (j in 0..n) dot(x0 + (x1 - x0) * j / n, y0 + (y1 - y0) * j / n, 2, Cream)
        }
        for (x in 0 until 32) dot(x, 31, 1, Color(0xFF58635B))
        line(1, 2); line(1, 3); line(1, 4); line(2, 5); line(2, 6)
        dot(p[0] - 1, p[1] - 4, 3, Orange)
    }
}

@Composable
fun ExerciseLibrary(pick: (Ex) -> Unit) {
    var category by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    val visible = exs.filter { (category == "All" || it.category == category) &&
        (query.isBlank() || it.name.contains(query, true) || it.group.contains(query, true)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        item {
            Header("THE MOVEMENT LIBRARY", "Choose your\nnext move.", "Every activity. One place. Your pace.")
            Spacer(Modifier.height(9.dp))
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search activities") }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("All") + activityCategories).forEach { item ->
                    FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                }
            }
            Text(visible.size.toString() + " ACTIVITIES", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        items(visible) { e ->
            Card(Modifier.fillMaxWidth().clickable { pick(e) }, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xFF29352B), shape = RoundedCornerShape(12.dp)) { Pixel(e.pose, Modifier.size(72.dp).padding(4.dp)) }
                    Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(e.category.uppercase(), color = Orange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(e.name, color = Cream, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(e.group, color = Muted, fontSize = 11.sp)
                        Text(e.how, color = Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("↗", color = Mint, fontSize = 22.sp)
                }
            }
        }
    }
}

@Composable
fun WorkoutDetail(e: Ex, playlists: List<PL>, all: List<Song>, saved: () -> Unit, back: () -> Unit) {
    val c = LocalContext.current
    var mode by remember { mutableStateOf("Off") }
    var started by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(started) { while (started > 0L) { now = System.currentTimeMillis(); delay(500) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            TextButton(onClick = back) { Text("← BACK", color = Mint) }
            Text(e.category.uppercase() + " / " + e.group.uppercase(), color = Orange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(e.name, color = Cream, fontSize = 29.sp, fontWeight = FontWeight.Black)
        }
        item { Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF29352B)), shape = RoundedCornerShape(20.dp)) {
            Pixel(e.pose, Modifier.fillMaxWidth().height(190.dp).padding(12.dp))
        } }
        item {
            Section("HOW TO DO IT")
            Text(e.how, color = Cream, fontSize = 14.sp)
            Text("COACH'S CUE", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(e.tip, color = Muted, fontSize = 13.sp)
        }
        item {
            Section("FUEL & RECOVERY")
            Text(diet[e.category] ?: diet[e.group] ?: "Eat balanced meals and stay hydrated.", color = Cream, fontSize = 13.sp)
            Text("General wellness information, not medical advice.", color = Muted, fontSize = 10.sp)
        }
        item {
            Section("YOUR SOUNDTRACK")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                (listOf("Off", "Random") + playlists.map { it.name } + "Spotify").forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                }
            }
            if (Player.now.isNotEmpty()) Text("♫ " + Player.now, color = Mint, fontSize = 12.sp)
        }
        item {
            if (started == 0L) Button(onClick = { started = System.currentTimeMillis(); now = started; startMusic(c, mode, all, playlists) },
                modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                Text("START WORKOUT ▶", fontWeight = FontWeight.Black)
            } else {
                val sec = (now - started).coerceAtLeast(0L) / 1000L
                Text("%02d:%02d".format(sec / 60, sec % 60), color = Mint, fontSize = 42.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                Button(onClick = {
                    saveHist(c, e.name, started, System.currentTimeMillis(), e.category)
                    Player.stop(); started = 0L; saved()
                }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text("FINISH & SAVE SESSION ✓", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable

@Composable
fun MusicScreen(allSongs: List<Song>, requestPermission: () -> Unit) {
    val c = LocalContext.current
    var query by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("All") }
    var spotifyLink by remember { mutableStateOf(prefs(c).getString("sp", "") ?: "") }
    val filtered = allSongs.filter { it.title.contains(query, true) }
    val mix = when (mood) {
        "Workout" -> filtered.filter { it.title.contains("workout", true) || it.title.contains("gym", true) || it.title.contains("run", true) }
        "Focus" -> filtered.filter { it.title.contains("focus", true) || it.title.contains("lofi", true) || it.title.contains("ambient", true) }
        "Chill" -> filtered.filter { it.title.contains("chill", true) || it.title.contains("relax", true) || it.title.contains("acoustic", true) }
        else -> filtered
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Header("PIXELFIT SOUND", "Music for your movement.", "Your music library and workout soundtrack.")
            Card(colors = CardDefaults.cardColors(containerColor = Cream), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("NOW PLAYING", color = Color(0xFF687267), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(Player.now.ifBlank { "Choose a track" }, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { Player.previous(c) }) { Text("|◀", color = Ink) }
                        Button(onClick = { if (Player.playing) Player.pause() else Player.resume() }, colors = ButtonDefaults.buttonColors(containerColor = Orange)) {
                            Text(if (Player.playing) "Ⅱ PAUSE" else "▶ PLAY")
                        }
                        TextButton(onClick = { Player.next(c) }) { Text("▶|", color = Ink) }
                    }
                    TextButton(onClick = { Player.stop() }) { Text("STOP", color = Ink) }
                }
            }
        }
        item {
            Section("FIND YOUR SOUND")
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search songs on this phone") }, singleLine = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Workout", "Focus", "Chill").forEach { m ->
                    FilterChip(selected = mood == m, onClick = { mood = m }, label = { Text(m) })
                }
            }
            Button(onClick = { if (mix.isNotEmpty()) Player.start(c, mix, true) else requestPermission() },
                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                Text("SHUFFLE " + mood.uppercase() + " MIX")
            }
        }
        item { Section("YOUR MUSIC LIBRARY", allSongs.size.toString() + " TRACKS") }
        if (allSongs.isEmpty()) item {
            Text("No music found. Grant audio permission to browse songs stored on your phone.", color = Muted)
            OutlinedButton(onClick = requestPermission) { Text("GRANT MUSIC ACCESS") }
        }
        items(mix, key = { it.id }) { song ->
            Row(Modifier.fillMaxWidth().clickable { Player.start(c, listOf(song) + mix.filter { it.id != song.id }, false) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("♫", color = Mint, fontSize = 22.sp, modifier = Modifier.padding(10.dp))
                Text(song.title, color = Cream, modifier = Modifier.weight(1f), maxLines = 1)
                Text("▶", color = Mint)
            }
            HorizontalDivider(color = Panel)
        }
        item {
            Section("SPOTIFY")
            Text("Add a Spotify playlist link to open it from PixelFit. Full in-app Spotify streaming still needs Spotify developer authentication.", color = Muted, fontSize = 12.sp)
            OutlinedTextField(spotifyLink, { spotifyLink = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Spotify playlist URL") }, singleLine = true)
            Button(onClick = { prefs(c).edit().putString("sp", spotifyLink.trim()).apply() }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("SAVE SPOTIFY LINK") }
            if (spotifyLink.isNotBlank()) OutlinedButton(onClick = { try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(spotifyLink))) } catch (_: Exception) { } }) { Text("OPEN SPOTIFY ↗", color = Mint) }
        }
    }
}

fun Trends(history: List<H>) {
    val mins = history.sumOf { ((it.e - it.s).coerceAtLeast(0L) / 60000L) }
    val daily = (6 downTo 0).map { offset ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        val from = cal.timeInMillis
        history.filter { it.s >= from && it.s < from + 86400000L }.sumOf { ((it.e - it.s).coerceAtLeast(0L) / 60000L) }.toFloat()
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Header("YOUR DATA, YOUR PACE", "Trends &\nprogress.", "A clear view of the work you put in.") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("WORKOUTS", history.size.toString(), "all time", Modifier.weight(1f))
                Metric("ACTIVE TIME", mins.toString() + "m", "all time", Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Cream), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("LAST 7 DAYS", color = Color(0xFF465148), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(daily.sum().toInt().toString() + " active minutes", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Canvas(Modifier.fillMaxWidth().height(100.dp)) {
                        val max = (daily.maxOrNull() ?: 0f).coerceAtLeast(20f)
                        val slot = size.width / 7f
                        daily.forEachIndexed { i, v ->
                            val h = (v / max * size.height * .88f).coerceAtLeast(5f)
                            drawRoundRect(if (i == 6) Orange else Color(0xFF1B9D7A),
                                Offset(i * slot + slot * .22f, size.height - h), Size(slot * .56f, h),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(9f, 9f))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, color = Color(0xFF677168), fontSize = 10.sp) }
                    }
                }
            }
        }
        item {
            Section("ACTIVITY MIX")
            val counts = history.groupingBy { it.category }.eachCount().toList().sortedByDescending { it.second }
            if (counts.isEmpty()) Text("Your category breakdown appears after your first workout.", color = Muted, fontSize = 13.sp)
            counts.forEach { pair ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(pair.first, color = Cream, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Text(pair.second.toString() + " sessions", color = Mint, fontSize = 12.sp)
                }
                LinearProgressIndicator(progress = pair.second.toFloat() / history.size.coerceAtLeast(1),
                    modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange, trackColor = Panel)
            }
        }
        item {
            Section("CONSISTENCY")
            val activeDays = history.map { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(it.s)) }.distinct().size
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ring(activeDays / 20f, activeDays.toString(), "ACTIVE DAYS")
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Keep the chain going.", color = Cream, fontWeight = FontWeight.Bold)
                        Text("Every saved session adds to your progress record.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(history: List<H>, delete: (Long) -> Unit, update: (H) -> Unit) {
    var editing by remember { mutableStateOf<H?>(null) }
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val seconds = history.sumOf { ((it.e - it.s).coerceAtLeast(0L) / 1000L) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Header("YOUR TRAINING LOG", "History &\nrecords.", "Every session. Every small win.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Metric("SESSIONS", history.size.toString(), "saved", Modifier.weight(1f))
                Metric("TOTAL TIME", "%dh %02dm".format(seconds / 3600, (seconds % 3600) / 60), "active", Modifier.weight(1f))
            }
        }
        if (history.isEmpty()) item { Text("Nothing logged yet. Start a workout and your history will build here.", color = Muted) }
        items(history, key = { it.id }) { h ->
            val d = (h.e - h.s).coerceAtLeast(0L) / 1000L
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(h.n, color = Cream, fontWeight = FontWeight.Bold)
                            Text(h.category.uppercase(), color = Orange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { editing = h; name = h.n; note = h.note }) { Text("EDIT", color = Mint) }
                        TextButton(onClick = { delete(h.id) }) { Text("DELETE", color = Orange) }
                    }
                    Text(SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(h.s)), color = Muted, fontSize = 11.sp)
                    Text("%d min %02d sec".format(d / 60, d % 60), color = Mint, fontSize = 12.sp)
                    if (h.note.isNotBlank()) Text(h.note, color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
    if (editing != null) AlertDialog(onDismissRequest = { editing = null }, title = { Text("Edit workout record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Workout name") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Notes") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = {
            editing?.let { update(it.copy(n = name.trim().ifBlank { it.n }, note = note.trim())) }
            editing = null
        }) { Text("SAVE", color = Mint) } },
        dismissButton = { TextButton(onClick = { editing = null }) { Text("CANCEL") } })
}

@Composable
fun ProfileScreen() {
    val c = LocalContext.current
    var name by remember { mutableStateOf(prefs(c).getString("profile_name", "") ?: "") }
    var email by remember { mutableStateOf(prefs(c).getString("profile_email", "") ?: "") }
    var saved by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Header("THE PERSON BEHIND THE PROGRESS", "Your profile.", "Make PixelFit feel like yours.") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Cream), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(color = Mint, shape = RoundedCornerShape(50)) {
                        Text(name.firstOrNull()?.uppercase() ?: "P", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp))
                    }
                    Text(name.ifBlank { "PixelFit Athlete" }, color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    Text("PERSONAL PROFILE", color = Color(0xFF687267), fontSize = 10.sp)
                }
            }
        }
        item {
            Section("YOUR DETAILS")
            OutlinedTextField(name, { name = it; saved = false }, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(email, { email = it; saved = false }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(onClick = {
                prefs(c).edit().putString("profile_name", name.trim()).putString("profile_email", email.trim()).apply()
                saved = true
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text("SAVE PROFILE") }
            if (saved) Text("Profile saved on this device.", color = Mint, fontSize = 12.sp)
        }
        item {
            Section("ACCOUNT & CLOUD SYNC")
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Guest profile • Local only", color = Orange, fontWeight = FontWeight.Bold)
                    Text("Your workouts and profile are stored on this phone. Secure sign-in, cloud backup and multi-device sync need an authentication backend and project credentials. No password or account is collected until that is configured.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}
