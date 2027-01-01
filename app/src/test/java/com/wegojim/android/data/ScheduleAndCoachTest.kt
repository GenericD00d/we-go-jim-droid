package com.wegojim.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Mirrors the iOS WorkoutScheduleTests. */
class WorkoutScheduleTest {
    private val steps = listOf("push", "pull", "push").map { ScheduleStep(templateId = it) }
    private val schedule = WorkoutSchedule.save(null, " Split ", steps)

    @Test
    fun completionAdvancesOnceAndLoops() {
        assertEquals("Split", schedule.name)
        val second = schedule.advancedAfter(schedule.turnId, "push")!!
        assertEquals(steps[1].id, second.nextStepId)
        assertNull("the same workout can't advance it again", second.advancedAfter(schedule.turnId, "push"))
        assertNull("another template doesn't count", second.advancedAfter(second.turnId, "push"))
        assertNull("nor does a workout started outside the schedule", second.advancedAfter(null, "pull"))
        assertEquals(steps[0].id, second.advanced().advanced().nextStepId)
    }

    @Test
    fun returningToAStepIsANewTurn() {
        val back = schedule.selecting(steps[1].id).selecting(steps[0].id)
        assertEquals(schedule.nextStepId, back.nextStepId)
        assertNull(back.advancedAfter(schedule.turnId, "push"))
        assertEquals(schedule, schedule.selecting(steps[0].id))
        val single = WorkoutSchedule.save(null, "One", steps.take(1))
        assertNotEquals(single.turnId, single.advanced().turnId)
    }

    @Test
    fun editingKeepsItsPlace() {
        val current = schedule.advanced()
        val reordered = WorkoutSchedule.save(current, "Split", steps.reversed())
        assertEquals(current.nextStepId to current.turnId, reordered.nextStepId to reordered.turnId)

        val replaced = WorkoutSchedule.save(current, "Split", steps.map { if (it.id == steps[1].id) it.copy(templateId = "legs") else it })
        assertEquals(current.nextStepId, replaced.nextStepId)
        assertNotEquals(current.turnId, replaced.turnId)

        assertEquals("moves on past a removed step", steps[2].id, WorkoutSchedule.save(current, "Split", steps - steps[1]).nextStepId)
        assertEquals("and wraps", steps[0].id, WorkoutSchedule.save(current.advanced(), "Split", steps.take(2)).nextStepId)
        assertEquals(steps[1].id, WorkoutSchedule.save(null, "Split", steps, steps[1].id).nextStepId)
        assertTrue(runCatching { WorkoutSchedule.save(null, " ", steps) }.isFailure)
        assertTrue(runCatching { WorkoutSchedule.save(null, "Split", emptyList()) }.isFailure)
    }

    @Test
    fun backupRoundTripAndValidation() {
        val backup = BackupFile(workoutSchedule = schedule.advanced())
        val text = AppJson.encodeToString(BackupFile.serializer(), backup)
        assertEquals(backup.workoutSchedule, AppJson.decodeFromString(BackupFile.serializer(), text).workoutSchedule)
        assertTrue(schedule.isValid)
        assertFalse(schedule.copy(nextStepId = "gone").isValid)
        assertFalse(schedule.copy(steps = steps + steps[0]).isValid)
    }
}

/** Mirrors the coach cases in the iOS ProfileDataEfficiencyTests. */
class WeeklyCoachTest {
    private val monday = LocalDate.of(2026, 11, 23)
    private val saturday = monday.minusDays(2)

    private fun fact(day: LocalDate, exercise: String = "bench", volume: Double = 500.0, session: String = "$day", reps: Int = 10, unit: LoadUnit = LoadUnit.kg, name: String = exercise) =
        SetFactEntity(
            setId = newId(), workoutId = session, exerciseUuid = exercise, exerciseName = name,
            completedAt = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            setIndex = 0, weight = volume / reps, weightKg = volume / reps, reps = reps, unit = unit, e1rmKg = 0.0, volumeKg = volume, isWarmup = false,
        )

    private fun squats() = (1..6).map { fact(saturday.minusDays(7L * it), "squat") }

    @Test
    fun weekendTrainingCarriesIntoMondayAndOnlyLoggedLiftsCompare() {
        val facts = squats() + fact(saturday.minusDays(7)) + fact(saturday.minusDays(14)) + fact(saturday, volume = 750.0) + fact(monday, "new-lift")
        for ((day, workouts) in listOf(monday.minusDays(1) to 1, monday to 2)) {
            val brief = WeeklyCoach.build(facts, day)
            assertEquals(workouts, brief.workouts)
            assertTrue(brief.canCompare)
            assertEquals(listOf("bench"), brief.rising.map { it.exerciseUuid })
            assertEquals(50.0, brief.rising.single().deltaPct, 0.0)
            assertTrue("squat wasn't trained, which isn't a drop", brief.watch.isEmpty())
            assertEquals("You logged 50% more work per session for bench.", brief.recap)
        }
        val empty = WeeklyCoach.build(facts, monday.plusDays(7))
        assertEquals(0, empty.workouts)
        assertNull(empty.volumeDelta)
        assertTrue(empty.followUps.isEmpty())
    }

    @Test
    fun baselineSkipsEmptyPeriods() {
        val start = monday.minusDays(6)
        val brief = WeeklyCoach.build((0..9).map { fact(start.minusDays(21L * it)) }, monday)
        assertEquals(start..monday, brief.period)
        assertEquals(6, brief.baselinePeriods)
        // iOS reports the same span with an exclusive end, 126 to 14 days before the period.
        assertEquals(start.minusDays(126)..start.minusDays(15), brief.baseline)
        assertEquals(0.0, brief.volumeDelta!!, 0.0)
        assertEquals("Your lifting volume matched your usual amount.", brief.recap)
    }

    @Test
    fun needsSixPeriodsAndIgnoresAssistance() {
        val five = WeeklyCoach.build(squats().take(5) + fact(monday, "squat"), monday)
        assertFalse(five.canCompare)
        assertEquals("Building your baseline", five.preview)

        val dips = (squats() + (1..6).map { fact(saturday.minusDays(7L * it), "dip", name = "Assisted Dip") })
        val brief = WeeklyCoach.build(dips + fact(monday, "squat", 250.0) + fact(monday, "dip", 900.0, name = "Assisted Dip"), monday)
        assertTrue(brief.rising.isEmpty())
        assertEquals(-50.0, brief.watch.single().deltaPct, 0.0)
        assertEquals(-50.0, brief.volumeDelta!!, 0.0)
    }

    @Test
    fun bodyweightLiftsCompareReps() {
        fun pullUp(day: LocalDate, reps: Int) = fact(day, "pull-up", 0.0, reps = reps, unit = LoadUnit.bodyweight)
        val brief = WeeklyCoach.build((1..6).map { pullUp(saturday.minusDays(7L * it), 10) } + pullUp(monday, 12), monday)
        assertEquals(20.0, brief.rising.single().deltaPct, 0.0)
        assertNull(brief.volumeDelta)
    }
}
