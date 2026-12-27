package com.ruqah.chess.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val pgn: String, val result: String, val opponent: String,
    val accuracy: Int, val createdAt: Long, val moveTimesCsv: String = ""
)
@Entity(tableName = "active_game")
data class ActiveGameAutosaveEntity(
    @PrimaryKey val id: Int = 1, val fen: String, val sansCsv: String,
    val mode: String, val opponent: String, val updatedAt: Long, val moveTimesCsv: String = ""
)
@Entity(tableName = "blunder_cards")
data class BlunderCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fen: String, val bestMoveUci: String, val playedMoveUci: String,
    val motifAr: String, val difficulty: Double = 5.0, val stability: Double = 1.0,
    val dueDateEpochDay: Long = 0, val reps: Int = 0, val lapses: Int = 0
)
@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(@PrimaryKey val lessonId: String, val completed: Boolean, val updatedAt: Long)
@Entity(tableName = "daily_activity")
data class DailyActivityEntity(@PrimaryKey val epochDay: Long, val count: Int)
@Entity(tableName = "puzzle_attempts")
data class PuzzleAttemptEntity(@PrimaryKey val puzzleId: String, val solved: Boolean, val attempts: Int, val updatedAt: Long)

@Dao interface RuqahDao {
    @Insert suspend fun insertGame(g: SavedGameEntity): Long
    @Query("SELECT * FROM saved_games ORDER BY createdAt DESC") fun games(): Flow<List<SavedGameEntity>>
    @Query("SELECT * FROM saved_games ORDER BY createdAt DESC") suspend fun gamesOnce(): List<SavedGameEntity>
    @Query("DELETE FROM saved_games WHERE id = :id") suspend fun deleteGame(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveActive(a: ActiveGameAutosaveEntity)
    @Query("SELECT * FROM active_game WHERE id = 1") fun active(): Flow<ActiveGameAutosaveEntity?>
    @Query("DELETE FROM active_game") suspend fun clearActive()
    @Insert suspend fun insertBlunder(b: BlunderCardEntity): Long
    @Query("SELECT * FROM blunder_cards WHERE dueDateEpochDay <= :today ORDER BY dueDateEpochDay") fun dueBlunders(today: Long): Flow<List<BlunderCardEntity>>
    @Query("SELECT * FROM blunder_cards ORDER BY id DESC") fun allBlunders(): Flow<List<BlunderCardEntity>>
    @Update suspend fun updateBlunder(b: BlunderCardEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLesson(l: LessonProgressEntity)
    @Query("SELECT * FROM lesson_progress") fun lessons(): Flow<List<LessonProgressEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveActivity(a: DailyActivityEntity)
    @Query("SELECT * FROM daily_activity ORDER BY epochDay") fun activity(): Flow<List<DailyActivityEntity>>
    @Query("SELECT * FROM daily_activity WHERE epochDay = :day") suspend fun activityOnce(day: Long): DailyActivityEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun savePuzzle(p: PuzzleAttemptEntity)
    @Query("SELECT * FROM puzzle_attempts") fun puzzles(): Flow<List<PuzzleAttemptEntity>>
    @Query("DELETE FROM saved_games") suspend fun clearGames()
    @Query("DELETE FROM blunder_cards") suspend fun clearBlunders()
    @Query("DELETE FROM lesson_progress") suspend fun clearLessons()
    @Query("DELETE FROM daily_activity") suspend fun clearActivity()
    @Query("DELETE FROM puzzle_attempts") suspend fun clearPuzzles()
}

@Database(
    entities = [SavedGameEntity::class, ActiveGameAutosaveEntity::class, BlunderCardEntity::class,
        LessonProgressEntity::class, DailyActivityEntity::class, PuzzleAttemptEntity::class],
    version = 1, exportSchema = false
)
abstract class RuqahDatabase : RoomDatabase() {
    abstract fun dao(): RuqahDao
    companion object {
        @Volatile private var instance: RuqahDatabase? = null
        fun get(context: Context): RuqahDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RuqahDatabase::class.java, "ruqah.db")
                .fallbackToDestructiveMigration().build().also { instance = it }
        }
    }
}

private val Context.dataStore by preferencesDataStore(name = "ruqah_prefs")

data class UserPrefs(
    val onboardingCompleted: Boolean? = null,
    val themeMode: String = "RUQAH_HERITAGE",
    val moveConfirmEnabled: Boolean = false,
    val tacticalXRayEnabled: Boolean = false,
    val colorblindMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val pieceStyle: String = "HERITAGE",
    val streakDays: Int = 0,
    val streakFreezeAvailable: Boolean = true,
    val beginnerMode: Boolean = false,
    val puzzleElo: Int = 800,
    val lastActiveEpochDay: Long = 0
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_completed")
        val theme = stringPreferencesKey("theme_mode")
        val moveConfirm = booleanPreferencesKey("move_confirm")
        val xray = booleanPreferencesKey("tactical_xray")
        val colorblind = booleanPreferencesKey("colorblind")
        val sound = booleanPreferencesKey("sound")
        val haptics = booleanPreferencesKey("haptics")
        val pieceStyle = stringPreferencesKey("piece_style")
        val streak = intPreferencesKey("streak_days")
        val freeze = booleanPreferencesKey("streak_freeze")
        val beginner = booleanPreferencesKey("beginner_mode")
        val puzzleElo = intPreferencesKey("puzzle_elo")
        val lastDay = androidx.datastore.preferences.core.longPreferencesKey("last_active_day")
    }
    // A missing key must read as "not completed yet" (false), never null:
    // null is reserved for "DataStore has not emitted yet" (the splash state).
    // Returning null here left first-time users stuck on the splash forever,
    // because onboarding_completed is only written after onboarding finishes.
    // The catch keeps a corrupted prefs file from hanging the splash too.
    val prefs: Flow<UserPrefs> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
        UserPrefs(
            onboardingCompleted = p[Keys.onboarding] ?: false,
            themeMode = p[Keys.theme] ?: "RUQAH_HERITAGE",
            moveConfirmEnabled = p[Keys.moveConfirm] ?: false,
            tacticalXRayEnabled = p[Keys.xray] ?: false,
            colorblindMode = p[Keys.colorblind] ?: false,
            soundEnabled = p[Keys.sound] ?: true,
            hapticsEnabled = p[Keys.haptics] ?: true,
            pieceStyle = p[Keys.pieceStyle] ?: "HERITAGE",
            streakDays = p[Keys.streak] ?: 0,
            streakFreezeAvailable = p[Keys.freeze] ?: true,
            beginnerMode = p[Keys.beginner] ?: false,
            puzzleElo = p[Keys.puzzleElo] ?: 800,
            lastActiveEpochDay = p[Keys.lastDay] ?: 0L
        )
    }
    suspend fun setOnboarding(done: Boolean) { context.dataStore.edit { it[Keys.onboarding] = done } }
    suspend fun setTheme(v: String) { context.dataStore.edit { it[Keys.theme] = v } }
    suspend fun setMoveConfirm(v: Boolean) { context.dataStore.edit { it[Keys.moveConfirm] = v } }
    suspend fun setXRay(v: Boolean) { context.dataStore.edit { it[Keys.xray] = v } }
    suspend fun setColorblind(v: Boolean) { context.dataStore.edit { it[Keys.colorblind] = v } }
    suspend fun setSound(v: Boolean) { context.dataStore.edit { it[Keys.sound] = v } }
    suspend fun setHaptics(v: Boolean) { context.dataStore.edit { it[Keys.haptics] = v } }
    suspend fun setPieceStyle(v: String) { context.dataStore.edit { it[Keys.pieceStyle] = v } }
    suspend fun setBeginner(v: Boolean) { context.dataStore.edit { it[Keys.beginner] = v } }
    suspend fun setPuzzleElo(v: Int) { context.dataStore.edit { it[Keys.puzzleElo] = v } }
    suspend fun touchStreak(today: Long) {
        context.dataStore.edit { p ->
            val last = p[Keys.lastDay] ?: 0L; val streak = p[Keys.streak] ?: 0
            if (last != today) {
                p[Keys.streak] = when {
                    last == today - 1 -> streak + 1
                    last == today - 2 && (p[Keys.freeze] ?: true) -> { p[Keys.freeze] = false; streak + 1 }
                    else -> 1
                }
                p[Keys.lastDay] = today
            }
        }
    }
}

object RuquahDbHolder {
    fun dao(context: Context): RuqahDao = RuqahDatabase.get(context).dao()
}
