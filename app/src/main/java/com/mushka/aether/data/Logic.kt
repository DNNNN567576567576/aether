package com.mushka.aether.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Pure functions only, so they're covered by plain JVM unit tests.

val DAYS = DayOfWeek.entries // MONDAY..SUNDAY, matches the Routine.days bit order
fun dayBit(d: DayOfWeek) = 1 shl (d.value - 1)
fun Routine.on(d: DayOfWeek) = days and dayBit(d) != 0

/** Leading number of a rep prescription: "8-12" -> 8, "10" -> 10, "AMRAP" -> null. */
fun firstRep(target: String): Int? = Regex("""^\s*(\d+)""").find(target)?.groupValues?.get(1)?.toInt()

/** What a set's number counts, from its prescription: "30-60s" -> "s", "20-30 min" -> "min", else "reps". */
fun repUnit(target: String): String = when {
    Regex("""\d\s*min""").containsMatchIn(target) -> "min"
    Regex("""\d\s*s\b""").containsMatchIn(target) -> "s"
    else -> "reps"
}

/** "10/arm" -> "arm": the set counts once both sides are done. */
fun perSide(target: String): String? = Regex("""/\s*(arm|side|hand|leg|direction)""").find(target)?.groupValues?.get(1)

/** Active workout time: wall time minus paused time, frozen while paused. */
fun Session.elapsed(now: Long): Long = ((finishedAt ?: pausedAt ?: now) - startedAt - pausedMs).coerceAtLeast(0)

/** Epley estimated one-rep max. */
fun estimate1rm(weight: Double, reps: Int): Double = when {
    reps <= 0 || weight <= 0 -> 0.0
    reps == 1 -> weight
    else -> weight * (1 + reps / 30.0)
}

fun slug(name: String) = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "exercise" }

fun uniqueId(name: String, taken: Set<String>): String {
    val base = slug(name)
    if (base !in taken) return base
    return generateSequence(2) { it + 1 }.map { "$base-$it" }.first { it !in taken }
}

fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
fun LocalDate.weekStart(): LocalDate = minusDays((dayOfWeek.value - 1).toLong())

data class Record(
    val exerciseId: String,
    val name: String,
    val bestWeight: Double,
    val bestWeightReps: Int,
    val best1rm: Double,
    val maxReps: Int,
    val lastPrAt: Long,
    val unit: String,
)

// ponytail: recomputed in memory from all completed sets; fine for one person's years of logs.
// Move to SQL aggregates if it ever gets slow.
fun personalRecords(sets: List<LoggedSet>): List<Record> =
    sets.groupBy { it.set.exerciseId }.map { (id, list) ->
        val heaviest = list.maxWith(compareBy<LoggedSet> { it.set.weight ?: 0.0 }.thenBy { it.set.reps ?: 0 })
        val best1rm = list.maxOf { estimate1rm(it.set.weight ?: 0.0, it.set.reps ?: 0) }
        Record(
            exerciseId = id,
            name = list.last().set.exerciseName,
            bestWeight = heaviest.set.weight ?: 0.0,
            bestWeightReps = heaviest.set.reps ?: 0,
            best1rm = best1rm,
            maxReps = list.maxOf { it.set.reps ?: 0 },
            lastPrAt = heaviest.startedAt,
            unit = repUnit(list.last().set.targetReps),
        )
    }.sortedByDescending { it.lastPrAt }

data class Point(val at: Long, val topWeight: Double, val est1rm: Double, val reps: Int)

/** One point per session for an exercise: heaviest set, best e1RM, total reps. */
fun progressFor(sets: List<LoggedSet>, exerciseId: String): List<Point> =
    sets.filter { it.set.exerciseId == exerciseId }.groupBy { it.set.sessionId }.values.map { s ->
        Point(
            at = s.first().startedAt,
            topWeight = s.maxOf { it.set.weight ?: 0.0 },
            est1rm = s.maxOf { estimate1rm(it.set.weight ?: 0.0, it.set.reps ?: 0) },
            reps = s.sumOf { it.set.reps ?: 0 },
        )
    }.sortedBy { it.at }

fun volume(sets: List<SetLog>) = sets.filter { it.done }.sumOf { (it.weight ?: 0.0) * (it.reps ?: 0) }

/** Completed sets per week for the [weeks] weeks ending with the week containing [today]. */
fun setsPerWeek(sets: List<LoggedSet>, today: LocalDate, weeks: Int = 8): List<Pair<LocalDate, Int>> {
    val counts = sets.groupingBy { it.startedAt.toDate().weekStart() }.eachCount()
    val thisWeek = today.weekStart()
    return (weeks - 1 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }.map { it to (counts[it] ?: 0) }
}

// ---- plan.json ----

data class PlanItem(val exerciseId: String, val sets: Int?, val reps: String?, val restSec: Int?)
data class PlanRoutine(val name: String, val days: Int, val items: List<PlanItem>)
data class Plan(val version: Int, val exercises: List<Exercise>, val routines: List<PlanRoutine>)

private fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).map { getString(it) }
private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
private fun JSONObject.str(k: String) = optString(k, "")

fun parsePlan(json: String): Plan {
    val root = JSONObject(json)
    val exercises = root.optJSONArray("exercises").objects().map { o ->
        Exercise(
            id = o.getString("id"),
            name = o.getString("name"),
            muscles = o.str("muscles"),
            equipment = o.str("equipment"),
            difficulty = o.str("difficulty"),
            sets = o.optInt("sets", 3),
            reps = o.optString("reps", "10"),
            restSec = o.optInt("restSec", 90),
            summary = o.str("summary"),
            startPosition = o.str("startPosition"),
            endPosition = o.str("endPosition"),
            steps = o.optJSONArray("steps").strings().joinToString("\n"),
            breathing = o.str("breathing"),
            mistakes = o.optJSONArray("mistakes").strings().joinToString("\n"),
            refId = o.optString("refId").ifEmpty { null },
            refNote = o.optString("refNote").ifEmpty { null },
        )
    }
    val ids = exercises.map { it.id }.toSet()
    val routines = root.optJSONArray("routines").objects().map { o ->
        val days = o.optJSONArray("days").strings().fold(0) { acc, d ->
            acc or dayBit(DAYS.first { it.name.startsWith(d.uppercase().take(3)) })
        }
        val items = o.optJSONArray("exercises").objects().map { i ->
            val id = i.getString("id")
            require(id in ids) { "Routine '${o.getString("name")}' references unknown exercise '$id'" }
            PlanItem(
                id,
                if (i.has("sets")) i.getInt("sets") else null,
                if (i.has("reps")) i.getString("reps") else null,
                if (i.has("restSec")) i.getInt("restSec") else null,
            )
        }
        PlanRoutine(o.getString("name"), days, items)
    }
    return Plan(root.optInt("version", 1), exercises, routines)
}

// ---- free-exercise-db (read-only reference data, never stored in Room) ----

data class RefExercise(
    val id: String,
    val name: String,
    val level: String,
    val equipment: String,
    val category: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val instructions: List<String>,
    val images: List<String>, // relative to assets/exercisedb/images/
) {
    val muscles get() = (primaryMuscles + secondaryMuscles).joinToString(", ") { it.replaceFirstChar(Char::uppercase) }
}

private fun String.cap() = replaceFirstChar(Char::uppercase)

fun parseExerciseDb(json: String): List<RefExercise> = JSONArray(json).objects().map { o ->
    RefExercise(
        id = o.getString("id"),
        name = o.getString("name"),
        level = o.optString("level").cap(),
        equipment = (if (o.isNull("equipment")) "" else o.optString("equipment")).cap(),
        category = o.optString("category").cap(),
        primaryMuscles = o.optJSONArray("primaryMuscles").strings(),
        secondaryMuscles = o.optJSONArray("secondaryMuscles").strings(),
        instructions = o.optJSONArray("instructions").strings(),
        images = o.optJSONArray("images").strings(),
    )
}

/** Copies a database entry into "my exercises"; source instructions become the steps, everything stays editable. */
fun RefExercise.toExercise(id: String) = Exercise(
    id = id, name = name, muscles = muscles, equipment = equipment, difficulty = level,
    steps = instructions.joinToString("\n"), refId = this.id,
)
