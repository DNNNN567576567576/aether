package com.mushka.aether.ui

import com.mushka.aether.media.ExerciseAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupTest {
    @Test fun everyRoutineGetsThreeAnimatedMoves() {
        for (name in listOf("Push A", "Pull B", "Legs A", "Push B", "Pull A", "Legs B", "Full Body", "Other")) {
            val moves = warmupFor(name)
            assertEquals(name, 3, moves.size)
            moves.forEach { assertTrue("$name: ${it.id}", it.id in ExerciseAnimations) }
            assertTrue(name, moves.none { it.id == "cat-cow" })
        }
    }
}
