package com.mushka.aether.ui

import com.mushka.aether.data.Routine
import com.mushka.aether.data.RoutineItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseSectionsTest {
    private fun item(r: Long, pos: Int, id: String) = RoutineItem(routineId = r, exerciseId = id, position = pos, sets = 3, reps = "10", restSec = 60)

    @Test fun sharedTailIsEveryDayAndABMerge() {
        val routines = listOf(Routine(1, "Push A"), Routine(2, "Pull A"), Routine(3, "Push B"))
        val items = listOf(
            item(1, 0, "bench"), item(1, 1, "plank"), item(1, 2, "chin"),
            item(2, 0, "row"), item(2, 1, "plank"), item(2, 2, "chin"),
            item(3, 0, "bench"), item(3, 1, "press"), item(3, 2, "plank"), item(3, 3, "chin"),
        )
        assertEquals(
            listOf("Every day" to listOf("plank", "chin"), "Push" to listOf("bench", "press"), "Pull" to listOf("row")),
            exerciseSections(routines, items),
        )
    }
}
