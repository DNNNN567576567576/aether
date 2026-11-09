package com.mushka.aether.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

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
            restSec = o.optInt("restSec", 60),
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
