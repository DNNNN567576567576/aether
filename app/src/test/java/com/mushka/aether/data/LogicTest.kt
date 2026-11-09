package com.mushka.aether.data

import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek

class LogicTest {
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
