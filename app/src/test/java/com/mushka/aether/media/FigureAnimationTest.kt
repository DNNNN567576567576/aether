package com.mushka.aether.media

import org.junit.Assert.assertEquals
import org.junit.Test

class FigureAnimationTest {
    @Test fun bonesKeepTheirLengthThroughoutEveryLoop() {
        for ((id, anim) in ExerciseAnimations) for (i in 0..300) {
            val j = solve(anim.poseAt(anim.duration * i / 300))
            for (b in Bone.entries) assertEquals("$id $b", b.length, (j.getValue(b.to) - j.getValue(b.from)).getDistance(), 1e-4f)
        }
    }

    @Test fun loopsAreSeamless() {
        for ((id, anim) in ExerciseAnimations) {
            assertEquals(id, anim.keys.first().pose, anim.keys.last().pose)
            val start = anim.poseAt(0f); val end = anim.poseAt(anim.duration - 1e-4f)
            for (b in Bone.entries) assertEquals("$id $b", start.getValue(b), end.getValue(b), 0.01f)
        }
    }

    @Test fun lateralRaiseStopsAtShoulderHeight() {
        val anim = ExerciseAnimations.getValue("lateral-raise")
        val top = solve(anim.poseAt(2.8f))
        assertEquals(top.getValue(Joint.SHOULDER_R).y, top.getValue(Joint.ELBOW_R).y, 1e-4f)
        assertEquals(top.getValue(Joint.SHOULDER_L).y, top.getValue(Joint.ELBOW_L).y, 1e-4f)
    }
}
