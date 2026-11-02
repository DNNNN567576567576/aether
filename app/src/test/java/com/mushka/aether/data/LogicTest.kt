package com.mushka.aether.data

import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class LogicTest {
    private fun logged(session: Long, ex: String, weight: Double?, reps: Int, at: Long) =
        LoggedSet(SetLog(sessionId = session, exerciseId = ex, exerciseName = ex, exerciseIndex = 0, setNumber = 1, targetReps = "", restSec = 0, reps = reps, weight = weight, done = true), at)

    @Test fun firstRepParsesRanges() {
        assertEquals(8, firstRep("8-12"))
        assertEquals(10, firstRep(" 10 "))
        assertNull(firstRep("AMRAP"))
    }

    @Test fun repUnits() {
        assertEquals("s", repUnit("30–60s"))
        assertEquals("s", repUnit("20s/hand"))
        assertEquals("min", repUnit("20–30 min"))
        assertEquals("reps", repUnit("10/arm"))
        assertEquals("reps", repUnit("max"))
        assertEquals(30, firstRep("30–60s"))
    }

    @Test fun epley() {
        assertEquals(100.0, estimate1rm(100.0, 1), 0.001)
        assertEquals(133.333, estimate1rm(100.0, 10), 0.001)
        assertEquals(0.0, estimate1rm(0.0, 10), 0.001)
    }

    @Test fun uniqueIds() {
        assertEquals("barbell-row", uniqueId("Barbell Row!", emptySet()))
        assertEquals("barbell-row-3", uniqueId("Barbell Row", setOf("barbell-row", "barbell-row-2")))
    }

    @Test fun recordsAndProgress() {
        val sets = listOf(
            logged(1, "bench", 80.0, 8, 1_000), logged(1, "bench", 85.0, 5, 1_000),
            logged(2, "bench", 85.0, 6, 2_000), logged(2, "pullup", null, 12, 2_000),
        )
        val bench = personalRecords(sets).first { it.exerciseId == "bench" }
        assertEquals(85.0, bench.bestWeight, 0.0)
        assertEquals(6, bench.bestWeightReps) // ties on weight broken by reps
        assertEquals(8, bench.maxReps)
        assertEquals(2_000, bench.lastPrAt)
        assertEquals(12, personalRecords(sets).first { it.exerciseId == "pullup" }.maxReps)

        val p = progressFor(sets, "bench")
        assertEquals(listOf(85.0, 85.0), p.map { it.topWeight })
        assertEquals(listOf(13, 6), p.map { it.reps })
    }

    @Test fun weekStartsMonday() {
        assertEquals(LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 18).weekStart())
        assertEquals(LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 12).weekStart())
    }

    @Test fun parsesPlan() {
        val plan = parsePlan(
            """{"version":2,"exercises":[{"id":"squat","name":"Back Squat","sets":5,"reps":"5","restSec":180,"steps":["a","b"],"mistakes":["x"]}],
               "routines":[{"name":"Legs","days":["Mon","THURSDAY"],"exercises":[{"id":"squat","reps":"3"}]}]}"""
        )
        assertEquals(2, plan.version)
        assertEquals("a\nb", plan.exercises[0].steps)
        val r = plan.routines[0]
        assertEquals(dayBit(DayOfWeek.MONDAY) or dayBit(DayOfWeek.THURSDAY), r.days)
        assertEquals(PlanItem("squat", null, "3", null), r.items[0])
    }

    @Test fun bundledPlanIsValid() {
        val plan = parsePlan(java.io.File("src/main/assets/plan.json").readText())
        assertEquals(7, plan.routines.size)
        val covered: Int = plan.routines.fold(0) { acc, r -> acc or r.days }
        assertEquals("every day of the week has a routine", 0b1111111, covered)
        plan.exercises.forEach { e ->
            listOf(e.summary, e.startPosition, e.endPosition, e.steps, e.breathing, e.mistakes).forEach { assertTrue(e.id, it.isNotBlank()) }
        }
    }

    @Test fun planLinksPointAtBundledDatabaseImages() {
        val db = parseExerciseDb(java.io.File("src/main/assets/exercisedb/exercises.json").readText()).associateBy { it.id }
        assertTrue(db.size > 800)
        val plan = parsePlan(java.io.File("src/main/assets/plan.json").readText())
        plan.exercises.mapNotNull { it.refId }.forEach { ref ->
            val e = db[ref] ?: error("plan links unknown database id $ref")
            assertTrue(ref, e.images.isNotEmpty())
            e.images.forEach { assertTrue(it, java.io.File("src/main/assets/exercisedb/images/$it").exists()) }
        }
        assertEquals(30, plan.exercises.count { it.refId != null })
    }

    @Test fun perSideTargets() {
        assertEquals("arm", perSide("10/arm"))
        assertEquals("direction", perSide("8/direction"))
        assertNull(perSide("10–12"))
    }

    @Test fun elapsedExcludesPauses() {
        val s = Session(routineId = 1, name = "x", startedAt = 0, pausedMs = 30_000)
        assertEquals(70_000L, s.elapsed(100_000))
        assertEquals(20_000L, s.copy(pausedAt = 50_000).elapsed(100_000)) // frozen while paused
        assertEquals(40_000L, s.copy(finishedAt = 70_000).elapsed(999_999))
    }

    @Test(expected = IllegalArgumentException::class)
    fun planRejectsUnknownExercise() {
        parsePlan("""{"exercises":[],"routines":[{"name":"X","exercises":[{"id":"nope"}]}]}""")
    }
}
