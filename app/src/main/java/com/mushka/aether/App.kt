package com.mushka.aether

import android.app.Application
import android.content.SharedPreferences
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import com.mushka.aether.data.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        db = Room.databaseBuilder(this, AppDb::class.java, "aether.db").build()
        dao = db.dao()
        prefs = getSharedPreferences("app", MODE_PRIVATE)
        Sfx.init(this)
        io.launch { seed() }
        io.launch {   // one-time cleanup: the user does not want any workout history
            if (!prefs.getBoolean("historyWiped", false)) { dao.deleteFinished(); prefs.edit().putBoolean("historyWiped", true).apply() }
        }
    }

    /**
     * Imports assets/plan.json once per plan "version"; the plan is the single source of truth (the app has no editor).
     * Exercises are added or updated by id and routines by name; an existing routine gets its exercise list rebuilt from the plan,
     * keeping any target weight already set for an exercise that stays; exercises no longer in the plan are removed
     * (logged history keeps its own copy of the name, so it is unaffected).
     */
    private suspend fun seed() {
        val plan = try {
            parsePlan(assets.open("plan.json").bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            Log.e("Aether", "plan.json is invalid", e); return
        }
        if (plan.version <= prefs.getInt("planVersion", 0)) return
        db.withTransaction {
            plan.exercises.forEach { dao.upsert(it) }
            val byId = plan.exercises.associateBy { it.id }
            val existing = dao.routinesNow().associateBy { it.name }
            plan.routines.forEach { r ->
                val rid = existing[r.name]?.id ?: dao.insert(Routine(name = r.name, days = r.days))
                val oldItems = dao.itemsNow(rid)
                val weights = oldItems.associate { it.exerciseId to it.weight }
                oldItems.forEach { dao.delete(it) }
                r.items.forEachIndexed { i, item ->
                    val ex = byId.getValue(item.exerciseId)
                    dao.insert(RoutineItem(0, rid, ex.id, i, item.sets ?: ex.sets, item.reps ?: ex.reps, item.restSec ?: ex.restSec, weights[ex.id]))
                }
            }
            dao.exercisesNow().filter { it.id !in byId }.forEach { dao.delete(it) }
            val names = plan.routines.map { it.name }.toSet()
            dao.routinesNow().filter { it.name !in names }.forEach { dao.delete(it) } // items cascade; sessions keep their own name
        }
        prefs.edit().putInt("planVersion", plan.version).apply()
    }

    companion object {
        lateinit var app: App
        lateinit var db: AppDb
        lateinit var dao: WorkoutDao
        lateinit var prefs: SharedPreferences

        /** App-wide scope for writes, so rotating or leaving a screen never cancels a save. */
        val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        fun write(block: suspend WorkoutDao.() -> Unit) { io.launch { dao.block() } }

        /** Creates the session and all its planned sets up front; prefills target weight or last time's weight. */
        suspend fun startSession(routine: Routine): Long = db.withTransaction {
            dao.activeSessionNow()?.let { return@withTransaction it.id }
            val names = dao.exercisesNow().associate { it.id to it.name }
            val sid = dao.insert(Session(routineId = routine.id, name = routine.name, startedAt = System.currentTimeMillis()))
            dao.insertSets(dao.itemsNow(routine.id).flatMapIndexed { index, item ->
                val weight = item.weight ?: dao.lastSet(item.exerciseId)?.weight
                (1..item.sets).map { n ->
                    SetLog(
                        sessionId = sid, exerciseId = item.exerciseId, exerciseName = names[item.exerciseId] ?: item.exerciseId,
                        exerciseIndex = index, setNumber = n, targetReps = item.reps, restSec = item.restSec,
                        reps = firstRep(item.reps), weight = weight,
                    )
                }
            })
            sid
        }

        /** Unchecked sets stay in the log as skipped; history, records and charts only count completed sets. */
        suspend fun finishSession(id: Long) = dao.finish(id, System.currentTimeMillis())
    }
}
