package com.pixelfit.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Ex(
    val name: String,
    val group: String,
    val pose: Int,
    val how: String,
    val tip: String,
    val category: String = "Gym"
)

data class H(
    val n: String,
    val s: Long,
    val e: Long,
    val id: Long = 0L,
    val category: String = "Gym",
    val note: String = ""
)

private class PixelFitDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "pixelfit.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE workouts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL,
                category TEXT NOT NULL DEFAULT 'Gym',
                note TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX workouts_started_at_idx ON workouts(started_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE workouts ADD COLUMN category TEXT NOT NULL DEFAULT 'Gym'")
            db.execSQL("ALTER TABLE workouts ADD COLUMN note TEXT NOT NULL DEFAULT ''")
        }
    }
}

private fun db(c: Context) = PixelFitDb(c)

fun prefs(c: Context) = c.getSharedPreferences("pf", Context.MODE_PRIVATE)

data class PL(val name: String, val ids: List<Long>)
data class Song(val id: Long, val title: String) {
    val uri: android.net.Uri
        get() = android.content.ContentUris.withAppendedId(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
        )
}

fun loadPL(c: Context): List<PL> =
    (prefs(c).getString("pl", "") ?: "").split(";;").filter { it.contains(":") }.map {
        val parts = it.split(":", limit = 2)
        PL(parts[0], parts[1].split(",").mapNotNull { s -> s.toLongOrNull() })
    }

fun savePL(c: Context, l: List<PL>) {
    prefs(c).edit().putString("pl", l.joinToString(";;") {
        it.name + ":" + it.ids.joinToString(",")
    }).apply()
}

fun loadHist(c: Context): List<H> {
    // One-time import of sessions created by the original SharedPreferences version.
    val preferences = prefs(c)
    if (!preferences.getBoolean("history_sqlite_migrated", false)) {
        val legacy = preferences.getString("h", "") ?: ""
        val writable = db(c).writableDatabase
        legacy.lineSequence().filter { it.count { ch -> ch == '|' } == 2 }.forEach { row ->
            val parts = row.split("|")
            val start = parts.getOrNull(1)?.toLongOrNull()
            val end = parts.getOrNull(2)?.toLongOrNull()
            if (start != null && end != null && end >= start) {
                val values = ContentValues().apply {
                    put("name", parts[0])
                    put("started_at", start)
                    put("ended_at", end)
                    put("category", "Gym")
                }
                writable.insert("workouts", null, values)
            }
        }
        preferences.edit().putBoolean("history_sqlite_migrated", true).apply()
    }
    val database = db(c).readableDatabase
    val result = mutableListOf<H>()
    database.query("workouts", arrayOf("id", "name", "started_at", "ended_at", "category", "note"),
        null, null, null, null, "started_at DESC").use { cursor ->
        while (cursor.moveToNext()) {
            result += H(
                n = cursor.getString(1),
                s = cursor.getLong(2),
                e = cursor.getLong(3),
                id = cursor.getLong(0),
                category = cursor.getString(4),
                note = cursor.getString(5)
            )
        }
    }
    return result
}

fun saveHist(c: Context, n: String, s: Long, e: Long, category: String = "Gym") {
    val values = ContentValues().apply {
        put("name", n)
        put("started_at", s)
        put("ended_at", e)
        put("category", category)
    }
    db(c).writableDatabase.insert("workouts", null, values)
}

fun updateHist(c: Context, item: H) {
    val values = ContentValues().apply {
        put("name", item.n)
        put("started_at", item.s)
        put("ended_at", item.e)
        put("category", item.category)
        put("note", item.note)
    }
    db(c).writableDatabase.update("workouts", values, "id = ?", arrayOf(item.id.toString()))
}

fun deleteHist(c: Context, id: Long) {
    db(c).writableDatabase.delete("workouts", "id = ?", arrayOf(id.toString()))
}

fun songs(c: Context): List<Song> {
    val out = mutableListOf<Song>()
    try {
        c.contentResolver.query(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(android.provider.MediaStore.Audio.Media._ID, android.provider.MediaStore.Audio.Media.TITLE),
            android.provider.MediaStore.Audio.Media.IS_MUSIC + "!=0", null,
            android.provider.MediaStore.Audio.Media.TITLE
        )?.use {
            while (it.moveToNext()) out.add(Song(it.getLong(0), it.getString(1) ?: "Song"))
        }
    } catch (_: Exception) { }
    return out
}

val activityCategories = listOf(
    "Gym", "Yoga", "Regular Exercise", "Sports", "Zumba",
    "Running", "Swimming", "Cycling"
)

val diet = mapOf(
    "Chest & Arms" to "Include protein-rich foods such as paneer, eggs, dal, soya, curd, chicken or fish. Hydrate throughout the day.",
    "Legs" to "Combine carbohydrates and protein: rice or roti with dal, banana, oats, sprouts and water.",
    "Core" to "Choose balanced meals with vegetables, fruit, fibre and adequate protein.",
    "Cardio" to "Hydrate before and after activity. A balanced meal with carbohydrates and protein supports recovery.",
    "Yoga" to "Stay hydrated and choose balanced meals. Avoid a heavy meal immediately before practice.",
    "Swimming" to "Hydrate even when exercising in water; include carbohydrates and protein in recovery meals.",
    "Cycling" to "For longer rides, plan fluids and carbohydrates; include protein after the ride.",
    "Sports" to "Prioritise hydration, balanced carbohydrates and protein for recovery.",
    "Zumba" to "Drink water before and after class. Include balanced carbohydrates and protein to support energy and recovery.",
    "Regular Exercise" to "Build meals around vegetables, fruit, whole grains and a protein source. Stay hydrated."
)

// Pixel stick-figure pose keyframes on a 32x32 grid.
val poses = listOf(
    listOf(intArrayOf(16,5,16,9,16,18,11,17,21,17,14,29,18,29), intArrayOf(16,5,16,9,16,18,7,4,25,4,8,29,24,29)),
    listOf(intArrayOf(16,5,16,9,16,18,12,12,20,12,14,29,18,29), intArrayOf(14,11,15,15,11,23,19,15,21,16,15,29,19,29)),
    listOf(intArrayOf(5,17,8,19,20,23,8,29,8,29,28,29,28,29), intArrayOf(5,24,8,25,20,27,10,29,10,29,28,29,28,29)),
    listOf(intArrayOf(16,5,16,9,16,18,13,19,19,19,14,29,18,29), intArrayOf(16,5,16,9,16,18,12,8,20,8,14,29,18,29)),
    listOf(intArrayOf(16,5,16,9,16,18,11,8,21,8,14,29,18,29), intArrayOf(16,5,16,9,16,18,12,1,20,1,14,29,18,29)),
    listOf(intArrayOf(16,5,16,9,16,18,12,17,20,17,14,29,18,29), intArrayOf(16,8,16,12,16,21,12,17,20,17,8,29,24,29)),
    listOf(intArrayOf(5,21,8,22,20,26,8,29,8,29,28,29,28,29), intArrayOf(5,21,8,22,20,24,8,29,8,29,28,29,28,29))
)

val exs = listOf(
    Ex("Push-ups", "Chest & Arms", 2, "Hands under shoulders. Lower your chest with control, then press back up. Start with 3 sets of 8-12.", "Keep your body in a straight line.", "Gym"),
    Ex("Dumbbell Curl", "Chest & Arms", 3, "Keep elbows close to your sides. Curl the weights, then lower slowly. 3 sets of 10-12.", "Avoid swinging your torso.", "Gym"),
    Ex("Shoulder Press", "Chest & Arms", 4, "Start with weights at shoulder height. Press overhead and lower with control. 3 sets of 8-10.", "Keep ribs down and core engaged.", "Gym"),
    Ex("Squats", "Legs", 1, "Stand about shoulder-width apart. Sit down between your hips, then stand. 3 sets of 10-15.", "Keep heels grounded.", "Gym"),
    Ex("Lunges", "Legs", 5, "Step forward, lower under control, then push back. 3 sets of 8 each side.", "Use a comfortable range of motion.", "Gym"),
    Ex("Plank", "Core", 6, "Support yourself on forearms and toes. Hold 20-40 seconds for 3 rounds.", "Keep hips level.", "Gym"),
    Ex("Mountain Climbers", "Core", 6, "From a stable high plank, alternate bringing knees forward for 3 rounds of 20 seconds.", "Avoid bouncing your hips.", "Gym"),
    Ex("Mountain Pose", "Standing", 0, "Stand tall with feet grounded, shoulders relaxed and even breathing for 5-8 breaths.", "Distribute weight evenly across both feet.", "Yoga"),
    Ex("Tree Pose", "Balance", 1, "Balance on one foot and place the other foot on your ankle or inner calf. Hold 20 seconds each side.", "Use a wall for balance; avoid pressing on the knee.", "Yoga"),
    Ex("Cat-Cow", "Mobility", 5, "On hands and knees, gently alternate arching and rounding your back with each breath for 8 cycles.", "Move slowly without forcing your spine.", "Yoga"),
    Ex("Child's Pose", "Recovery", 6, "From kneeling, fold hips toward heels and reach arms forward. Breathe for 30 seconds.", "Place support under knees if needed.", "Yoga"),
    Ex("Brisk Walking", "Low Impact", 0, "Walk at a pace that raises your breathing while still allowing conversation for 15-30 minutes.", "Wear comfortable shoes and choose a safe route.", "Regular Exercise"),
    Ex("Jumping Jacks", "Full Body", 0, "Step or jump feet apart while raising arms, then return. 3 rounds of 30 seconds.", "Land softly; use step-outs for low impact.", "Regular Exercise"),
    Ex("Wall Sit", "Strength", 1, "Slide down a wall until knees are comfortable, hold 15-30 seconds, then stand.", "Keep knees aligned with your feet.", "Regular Exercise"),
    Ex("High Knees", "Warm-up", 0, "March or run in place, lifting knees comfortably for 3 rounds of 20 seconds.", "Stay tall and move at a controlled pace.", "Regular Exercise"),
    Ex("Agility Steps", "Footwork", 5, "Move through short forward, lateral and back steps for 3 rounds of 20 seconds.", "Keep movements controlled and use a clear surface.", "Sports"),
    Ex("Jump Rope", "Conditioning", 0, "Start with short, low jumps for 3 rounds of 20 seconds, resting between rounds.", "Use supportive shoes and a suitable surface.", "Sports"),
    Ex("Shuttle Run", "Speed", 5, "Run between two safe markers at a controlled pace for 4 short rounds.", "Warm up first and leave enough stopping space.", "Sports"),
    Ex("Zumba Basic Step", "Dance Cardio", 0, "Step side to side with relaxed arms, following a steady beat for 2-3 minutes.", "Choose low-impact steps whenever needed.", "Zumba"),
    Ex("Salsa Step", "Dance Cardio", 1, "Step forward and back in rhythm, alternating sides for 2 minutes.", "Keep steps small and knees soft.", "Zumba"),
    Ex("Merengue March", "Dance Cardio", 5, "March in place to the beat, adding gentle hip and arm movements for 2 minutes.", "Stay relaxed through your shoulders.", "Zumba"),
    Ex("Easy Run", "Endurance", 0, "Begin with a brisk walk, then run at a conversational pace for 10-20 minutes.", "Increase duration gradually.", "Running"),
    Ex("Walking Intervals", "Intervals", 5, "Alternate 2 minutes brisk walking with 1 minute easy walking for 15 minutes.", "Choose a safe, even route.", "Running"),
    Ex("Freestyle Technique", "Technique", 0, "Practise relaxed body alignment and steady exhalation in the water with supervision.", "Swim only in a safe, supervised area.", "Swimming"),
    Ex("Kickboard Kicks", "Technique", 5, "With a kickboard and supervision, practise short, relaxed flutter-kick intervals.", "Avoid over-kicking from the knees.", "Swimming"),
    Ex("Easy Ride", "Endurance", 0, "Ride at a comfortable pace for 15-30 minutes on a safe route.", "Wear a helmet and check your brakes.", "Cycling"),
    Ex("Cycling Intervals", "Intervals", 5, "Alternate 1 minute brisk pedalling with 2 minutes easy pedalling for 5 rounds.", "Keep effort controlled and recover between intervals.", "Cycling")
)
