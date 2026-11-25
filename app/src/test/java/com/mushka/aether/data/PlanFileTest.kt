package com.mushka.aether.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlanFileTest {
    private val plan = parsePlan(File("src/main/assets/plan.json").readText())

    @Test fun routinesReferenceExistingExercises() {
        val ids = plan.exercises.map { it.id }.toSet()
        assertEquals(plan.exercises.size, ids.size)
        plan.routines.forEach { r -> r.items.forEach { assertTrue("${r.name}: ${it.exerciseId}", it.exerciseId in ids) } }
    }

    @Test fun everyExerciseHasAFigureDemo() {
        plan.exercises.forEach { assertTrue(it.id, it.id in com.mushka.aether.media.ExerciseAnimations) }
    }

    @Test fun restIsOneOfKnownValues() {
        assertTrue(plan.exercises.all { it.restSec == 60 })
        assertTrue(plan.routines.all { r -> r.items.all { (it.restSec ?: 60) in setOf(15, 45, 60) } })
    }

    @Test fun noMoreThanThreeSets() {
        assertTrue(plan.exercises.all { it.sets <= 3 })
        assertTrue(plan.routines.all { r -> r.items.all { (it.sets ?: 3) <= 3 } })
    }

    @Test fun repsAreFixedNumbers() {
        val reps = plan.exercises.map { it.reps } + plan.routines.flatMap { r -> r.items.mapNotNull { it.reps } }
        reps.forEach { assertFalse(it, it.contains("max", true) || it.contains('-') || it.contains('–')) }
    }

    @Test fun everyWeekdayHasExactlyOneRoutine() {
        DAYS.forEach { d -> assertEquals(d.name, 1, plan.routines.count { dayBit(d) and it.days != 0 }) }
    }
}
