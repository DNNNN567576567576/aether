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

    @Test fun setLabels() {
        for ((t, big, label) in listOf(
            Triple("45 s", "45", "seconds"), Triple("20 s", "20", "seconds"), Triple("30 s/side", "30", "seconds per side"),
            Triple("20 s/side", "20", "seconds per side"), Triple("10/side", "10", "reps per side"), Triple("15/leg", "15", "reps per leg"),
            Triple("15", "15", "reps"), Triple("1 min", "1", "minutes"),
        )) { assertEquals(t, big, bigTarget(t)); assertEquals(t, label, targetLabel(t)) }
        assertEquals("s", repUnit("30 s/side")); assertEquals(30, firstRep("30 s/side")); assertEquals("side", perSide("30 s/side"))
    }

    @Test fun parsesPlan() {
        val plan = parsePlan(
            """{"version":2,"exercises":[{"id":"squat","name":"Back Squat","sets":5,"reps":"5","restSec":180,"summary":"ignored"}],
               "routines":[{"name":"Legs","days":["Mon","THURSDAY"],"exercises":[{"id":"squat","reps":"3"}]}]}"""
        )
        assertEquals(2, plan.version)
        assertEquals(Exercise("squat", "Back Squat", 5, "5", 180), plan.exercises[0])
        val r = plan.routines[0]
        assertEquals(dayBit(DayOfWeek.MONDAY) or dayBit(DayOfWeek.THURSDAY), r.days)
        assertEquals(PlanItem("squat", null, "3", null), r.items[0])
    }

    @Test fun bundledPlanIsValid() {
        val plan = parsePlan(java.io.File("src/main/assets/plan.json").readText())
        assertEquals(7, plan.routines.size)
        val covered: Int = plan.routines.fold(0) { acc, r -> acc or r.days }
        assertEquals("every day of the week has a routine", 0b1111111, covered)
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
    }

    @Test(expected = IllegalArgumentException::class)
    fun planRejectsUnknownExercise() {
        parsePlan("""{"exercises":[],"routines":[{"name":"X","exercises":[{"id":"nope"}]}]}""")
    }
}
