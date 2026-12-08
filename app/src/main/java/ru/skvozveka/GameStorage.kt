package ru.skvozveka

import android.content.SharedPreferences
import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/** Serializable player preferences, independent of Compose and Android widgets. */
data class PlayerSettings(
    val language: String = "ru", val soundVolume: Int = 75, val musicVolume: Int = 55,
    val vibration: Boolean = true, val numbers: Boolean = true, val effects: Int = 1,
    val notifications: Boolean = false,
) {
    fun text(ru: String, en: String) = if (language == "en") en else ru
}

class GameStorage(private val preferences: SharedPreferences, context: Context, databaseName: String = "campaign.db") {
    private val database = object : SQLiteOpenHelper(context.applicationContext ?: context, databaseName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE campaign (slot INTEGER PRIMARY KEY CHECK(slot = 1), snapshot TEXT NOT NULL, last_seen INTEGER NOT NULL)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private fun write(game: Game, lastSeen: Long) {
        val values = ContentValues().apply {
            put("slot", 1)
            put("snapshot", encode(game).toString())
            put("last_seen", lastSeen)
        }
        database.writableDatabase.replaceOrThrow("campaign", null, values)
    }

    private fun read(column: String): String? =
        database.readableDatabase.query("campaign", arrayOf(column), "slot = 1", null, null, null, null)
            .use { if (it.moveToFirst()) it.getString(0) else null }

    internal fun close() { database.close() }

    var restoreError: Boolean = false
        private set
    fun settings() = PlayerSettings(
        language = if (preferences.getString("language", "ru") == "en") "en" else "ru",
        soundVolume = preferences.getInt("volume", 75).coerceIn(0, 100),
        musicVolume = preferences.getInt("musicVolume", 55).coerceIn(0, 100),
        vibration = preferences.getBoolean("vibration", true), numbers = preferences.getBoolean("numbers", true),
        effects = preferences.getInt("effects", 1).coerceIn(0, 2),
        notifications = preferences.getBoolean("notifications", false),
    )
    fun saveSettings(s: PlayerSettings) {
        preferences.edit().putString("language", s.language).putInt("volume", s.soundVolume)
            .putInt("musicVolume", s.musicVolume).putBoolean("vibration", s.vibration)
            .putBoolean("numbers", s.numbers).putInt("effects", s.effects)
            .putBoolean("notifications", s.notifications).apply()
    }
    fun tutorial(game: Game): TutorialProgress {
        // Existing players need the new boss/retry explanation, not basic attack/purchase lessons.
        val returning = game.kills > 0 || game.stage > 1 || game.arms.any { it > 1 } || game.shops.any { it > 0 }
        val knownBasics = if (returning) TutorialStep.ATTACK.bit or TutorialStep.UPGRADE.bit or TutorialStep.CITY.bit else 0
        return TutorialProgress(preferences.getInt("tutorialSeen", knownBasics),
            preferences.getBoolean("tutorialSkipped", false))
    }
    fun saveTutorial(progress: TutorialProgress) {
        preferences.edit().putInt("tutorialSeen", progress.seen)
            .putBoolean("tutorialSkipped", progress.skipped).apply()
    }
    fun save(g: Game) = write(g, System.currentTimeMillis())
    fun awaySeconds(now: Long) = ((now - (read("last_seen")?.toLong() ?: preferences.getLong("lastSeen", now))) / 1000.0).coerceAtLeast(0.0)
    fun restore(): Game {
        val stored = read("snapshot")
        val legacy = preferences.getString("save", null)
        val raw = stored ?: legacy ?: return Game()
        val game = runCatching { decode(JSONObject(raw)) }.getOrElse {
            restoreError = true
            listOfNotNull(legacy, preferences.getString("save_before_native", null))
                .firstNotNullOfOrNull { runCatching { decode(JSONObject(it)) }.getOrNull() } ?: Game()
        }
        if (stored == null) write(game, preferences.getLong("lastSeen", System.currentTimeMillis()))
        return game
    }
    companion object {
        fun encode(g: Game) = JSONObject().apply {
            put("version", 2); put("stage", g.stage); put("wave", g.wave); put("defeated", g.defeated)
            put("hp", g.remainingHp); put("bossMs", g.bossMs); put("farming", g.farming); put("endless", g.endless)
            put("gold", g.gold); put("xp", g.xp); put("level", g.level); put("equipped", g.equipped)
            put("arms", JSONArray(g.arms)); put("shops", JSONArray(g.shops)); put("modern", JSONArray(g.modern))
            put("modernLevels", JSONArray(g.modernLevels)); put("perks", JSONArray(g.perks))
            put("kills", g.kills); put("bosses", g.bosses); put("highest", g.highest)
        }
        fun decode(data: JSONObject): Game {
            val defaults = Game()
            fun ints(key: String, fallback: List<Int>) = fallback.mapIndexed { i, n ->
                (data.optJSONArray(key)?.optInt(i, n) ?: n).coerceAtLeast(0)
            }
            fun finite(key: String, fallback: Double) = data.optDouble(key, fallback).takeIf { it.isFinite() } ?: fallback
            val arms = ints("arms", defaults.arms).toMutableList().apply { this[0] = this[0].coerceAtLeast(1) }
            val equipped = data.optInt("equipped").takeIf { it in arms.indices && arms[it] > 0 } ?: 0
            val legacy = defaults.modern.mapIndexed { i, _ -> data.optJSONArray("modern")?.optBoolean(i) ?: false }
            val modern = ints("modernLevels", legacy.map { if (it) 1 else 0 }).mapIndexed { i, n ->
                n.coerceAtMost(businesses[i].forms.lastIndex)
            }
            val migratedEnd = data.optInt("version", 1) < 2 && data.optInt("stage") == 20 && data.optInt("endless") > 0
            return Game(stage = if (migratedEnd) 21 else data.optInt("stage", 1).coerceIn(1, LAST_STAGE),
                wave = if (migratedEnd) 1 else data.optInt("wave", 1).coerceIn(1, 10),
                defeated = if (migratedEnd) 0 else data.optInt("defeated").coerceIn(0, 10),
                remainingHp = if (migratedEnd) -1.0 else finite("hp", -1.0),
                bossMs = if (migratedEnd) 0 else data.optLong("bossMs").coerceIn(0, 60_000),
                farming = !migratedEnd && data.optBoolean("farming"),
                endless = if (migratedEnd) 0 else data.optInt("endless").coerceAtLeast(0),
                gold = finite("gold", 0.0).coerceAtLeast(0.0), xp = data.optLong("xp").coerceAtLeast(0),
                level = data.optInt("level", 1).coerceAtLeast(1), equipped = equipped, arms = arms,
                shops = ints("shops", defaults.shops), modern = modern.map { it > 0 }, modernLevels = modern,
                perks = ints("perks", defaults.perks).mapIndexed { i, n -> n.coerceAtMost(talents[i].limit) },
                kills = data.optLong("kills").coerceAtLeast(0), bosses = data.optLong("bosses").coerceAtLeast(0),
                highest = finite("highest", 0.0).coerceAtLeast(0.0))
        }
    }
}
