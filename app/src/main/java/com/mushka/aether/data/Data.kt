package com.mushka.aether.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** Text list fields (steps, mistakes) are stored one item per line. */
@Entity
data class Exercise(
    @PrimaryKey val id: String, // also the media file name: assets/media/<id>.mp4 etc.
    val name: String,
    val muscles: String = "",
    val equipment: String = "",
    val difficulty: String = "",
    val sets: Int = 3,
    val reps: String = "10",
    val restSec: Int = 90,
    val summary: String = "",
    val startPosition: String = "",
    val endPosition: String = "",
    val steps: String = "",
    val breathing: String = "",
    val mistakes: String = "",
    val refId: String? = null, // free-exercise-db id: demonstration photos + source instructions
    val refNote: String? = null, // how the database demo differs from this exercise, if it does
)

/** [days] is a bitmask, Monday = bit 0 … Sunday = bit 6. */
@Entity
data class Routine(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val days: Int = 0)

@Entity(
    foreignKeys = [
        ForeignKey(Routine::class, ["id"], ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: String,
    val position: Int,
    val sets: Int,
    val reps: String,
    val restSec: Int,
    val weight: Double? = null, // optional target; otherwise the last logged weight is prefilled
)

/** finishedAt == null means the workout is in progress (at most one). */
@Entity
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long?,
    val name: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val currentIndex: Int = 0,
    val restEndsAt: Long? = null,
    val pausedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val pausedMs: Long = 0,
    val holdStartedAt: Long? = null, // running stopwatch for the current timed set
)

/** No FK to Exercise on purpose: history survives deleting an exercise, so the name is copied. */
@Entity(
    foreignKeys = [ForeignKey(Session::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val exerciseIndex: Int,
    val setNumber: Int,
    val targetReps: String,
    val restSec: Int,
    val reps: Int? = null,
    val weight: Double? = null,
    val done: Boolean = false,
)

data class LoggedSet(@Embedded val set: SetLog, val startedAt: Long)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM Exercise ORDER BY name COLLATE NOCASE") fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM Exercise") suspend fun exercisesNow(): List<Exercise>
    @Query("SELECT * FROM Exercise WHERE id = :id") fun exercise(id: String): Flow<Exercise?>
    @Upsert suspend fun upsert(e: Exercise)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfMissing(e: Exercise)
    @Delete suspend fun delete(e: Exercise)
    @Query("SELECT * FROM Exercise WHERE refId = :refId LIMIT 1") suspend fun exerciseByRef(refId: String): Exercise?
    @Query("UPDATE Exercise SET refId = :refId, refNote = :note WHERE id = :id") suspend fun setRef(id: String, refId: String?, note: String?)
    @Query("UPDATE Exercise SET refId = :refId, refNote = :note WHERE id = :id AND refId IS NULL")
    suspend fun fillRefIfMissing(id: String, refId: String, note: String?)

    @Query("SELECT * FROM Routine ORDER BY id") fun routines(): Flow<List<Routine>>
    @Query("SELECT * FROM Routine") suspend fun routinesNow(): List<Routine>
    @Query("SELECT * FROM Routine WHERE id = :id") fun routine(id: Long): Flow<Routine?>
    @Insert suspend fun insert(r: Routine): Long
    @Query("UPDATE Routine SET name = :name WHERE id = :id") suspend fun renameRoutine(id: Long, name: String)
    @Query("UPDATE Routine SET days = :days WHERE id = :id") suspend fun setDays(id: Long, days: Int)
    @Delete suspend fun delete(r: Routine)

    @Query("SELECT * FROM RoutineItem ORDER BY routineId, position") fun allItems(): Flow<List<RoutineItem>>
    @Query("SELECT * FROM RoutineItem WHERE routineId = :id ORDER BY position") fun items(id: Long): Flow<List<RoutineItem>>
    @Query("SELECT * FROM RoutineItem WHERE routineId = :id ORDER BY position") suspend fun itemsNow(id: Long): List<RoutineItem>
    @Insert suspend fun insert(i: RoutineItem): Long
    @Delete suspend fun delete(i: RoutineItem)
    @Query("UPDATE RoutineItem SET sets = :sets, reps = :reps, restSec = :restSec, weight = :weight WHERE id = :id")
    suspend fun updateItem(id: Long, sets: Int, reps: String, restSec: Int, weight: Double?)
    @Query("UPDATE RoutineItem SET position = :position WHERE id = :id") suspend fun setPosition(id: Long, position: Int)

    @Query("SELECT * FROM Session WHERE finishedAt IS NULL LIMIT 1") fun activeSession(): Flow<Session?>
    @Query("SELECT * FROM Session WHERE finishedAt IS NULL LIMIT 1") suspend fun activeSessionNow(): Session?
    @Query("SELECT * FROM Session WHERE id = :id") fun session(id: Long): Flow<Session?>
    @Query("SELECT * FROM Session WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC") fun history(): Flow<List<Session>>
    @Insert suspend fun insert(s: Session): Long
    @Delete suspend fun delete(s: Session)
    /** The app keeps no history: finished workouts (and, by cascade, their sets) are removed. */
    @Query("DELETE FROM Session WHERE finishedAt IS NOT NULL") suspend fun deleteFinished()
    @Query("UPDATE Session SET currentIndex = :index WHERE id = :id") suspend fun setIndex(id: Long, index: Int)
    @Query("UPDATE Session SET restEndsAt = :at WHERE id = :id") suspend fun setRestEnd(id: Long, at: Long?)
    @Query(
        "UPDATE Session SET finishedAt = :at, restEndsAt = NULL, holdStartedAt = NULL, " +
            "pausedMs = pausedMs + CASE WHEN pausedAt IS NULL THEN 0 ELSE :at - pausedAt END, pausedAt = NULL WHERE id = :id"
    )
    suspend fun finish(id: Long, at: Long)
    @Query("UPDATE Session SET pausedAt = :at WHERE id = :id AND pausedAt IS NULL") suspend fun pause(id: Long, at: Long)
    /** Shifts every running timer by the paused duration so nothing advances while paused. */
    @Query(
        "UPDATE Session SET pausedMs = pausedMs + (:at - pausedAt), restEndsAt = restEndsAt + (:at - pausedAt), " +
            "holdStartedAt = holdStartedAt + (:at - pausedAt), pausedAt = NULL WHERE id = :id AND pausedAt IS NOT NULL"
    )
    suspend fun resume(id: Long, at: Long)
    @Query("UPDATE Session SET holdStartedAt = :at WHERE id = :id") suspend fun setHoldStart(id: Long, at: Long?)

    @Query("SELECT * FROM SetLog WHERE sessionId = :id ORDER BY exerciseIndex, setNumber") fun sets(id: Long): Flow<List<SetLog>>
    @Insert suspend fun insertSets(sets: List<SetLog>)
    @Delete suspend fun delete(s: SetLog)
    @Query("UPDATE SetLog SET reps = :reps WHERE id = :id") suspend fun setReps(id: Long, reps: Int?)
    @Query("UPDATE SetLog SET weight = :weight WHERE id = :id") suspend fun setWeight(id: Long, weight: Double?)
    @Query("UPDATE SetLog SET done = :done WHERE id = :id") suspend fun setDone(id: Long, done: Boolean)

    @Query(
        "SELECT SetLog.*, Session.startedAt AS startedAt FROM SetLog JOIN Session ON Session.id = SetLog.sessionId " +
            "WHERE Session.finishedAt IS NOT NULL AND SetLog.done = 1 ORDER BY Session.startedAt"
    )
    fun completedSets(): Flow<List<LoggedSet>>

    @Query(
        "SELECT SetLog.* FROM SetLog JOIN Session ON Session.id = SetLog.sessionId " +
            "WHERE Session.finishedAt IS NOT NULL AND SetLog.done = 1 AND exerciseId = :exerciseId " +
            "ORDER BY Session.startedAt DESC, setNumber DESC LIMIT 1"
    )
    suspend fun lastSet(exerciseId: String): SetLog?
}

// Schema changes: bump version and add an AutoMigration (or a manual Migration) so existing data is kept.
@Database(
    entities = [Exercise::class, Routine::class, RoutineItem::class, Session::class, SetLog::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): WorkoutDao
}
