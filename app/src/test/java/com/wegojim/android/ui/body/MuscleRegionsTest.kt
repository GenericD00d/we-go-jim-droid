package com.wegojim.android.ui.body

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleRegionsTest {
    @Test
    fun primaryWinsOverSecondary() {
        val (primary, secondary) = MuscleRegions.highlight(listOf("Chest"), listOf("Triceps", "Chest", "Shoulders"))
        assertEquals(setOf("chest"), primary)
        assertEquals(setOf("triceps", "deltoids"), secondary)
    }

    @Test
    fun tappedSubGroupsResolveToCatalogMuscles() {
        assertEquals("Chest", MuscleRegions.muscleFor("upper-chest"))
        assertEquals("Abs", MuscleRegions.muscleFor("serratus"))
        assertEquals("Back", MuscleRegions.muscleFor("lower-back"))
        assertEquals("Quadriceps", MuscleRegions.muscleFor("hip-flexors"))
        assertNull(MuscleRegions.muscleFor("knees"))
    }

    @Test
    fun rearMapTapsResolveToTheVisibleMuscle() {
        val back = MuscleRegions.selection("Back")
        assertTrue("rotator-cuff" in back)
        assertEquals("Back", MuscleRegions.muscleFor("rotator-cuff"))
        assertEquals("Traps", MuscleRegions.muscleFor("rhomboids", MuscleRegions.selection("Traps")))
        assertEquals("Back", MuscleRegions.muscleFor("rhomboids", back))
        assertEquals("Adductors", MuscleRegions.muscleFor("adductors"))
        assertTrue("adductors" !in MuscleRegions.selection("Hamstrings"))
        assertTrue("rear-deltoid" in MuscleRegions.selection("Shoulders"))
    }

    @Test
    fun overlappingTrapsAndRhomboidsReachTheStrongerHighlight() {
        for ((traps, rhomboids) in listOf(0.28 to 0.28, 0.88 to 0.28, 0.28 to 0.88)) {
            val layers = MuscleRegions.layered(mapOf("trapezius" to traps, "rhomboids" to rhomboids))
            val drawn = 1 - (1 - layers.getValue("trapezius")) * (1 - (layers["rhomboids"] ?: 0.0))
            assertEquals(maxOf(traps, rhomboids), drawn, 1e-9)
        }
    }

    @Test
    fun regionTakesStrongestMuscle() {
        val scores = MuscleRegions.regionScores(listOf("Abs" to 0.4, "Back" to 1.0))
        assertEquals(0.4, scores.getValue("obliques"), 0.0)
        assertEquals(1.0, scores.getValue("upper-back"), 0.0)
    }

    @Test
    fun everyMappedRegionExistsInTheArtwork() {
        val slugs = (BodyPaths.front + BodyPaths.back).map { it.slug }.toSet()
        val mapped = listOf("Biceps", "Shoulders", "Chest", "Back", "Quadriceps", "Hamstrings", "Glutes", "Triceps",
            "Calves", "Abs", "Forearms", "Traps", "Adductors").flatMap(MuscleRegions::regions)
        assertTrue(mapped.all { it in slugs })
        assertTrue((BodyPaths.front + BodyPaths.back).all { p -> p.all.all { it.startsWith("M") || it.startsWith("m") } })
    }
}
