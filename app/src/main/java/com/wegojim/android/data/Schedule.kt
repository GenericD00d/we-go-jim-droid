package com.wegojim.android.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
data class ScheduleStep(val id: String = newId(), val templateId: String)

/**
 * A looping order of templates (port of WorkoutSchedule). There is at most one,
 * so the row id is fixed.
 */
@Serializable
@Entity(tableName = "workout_schedule")
data class WorkoutSchedule(
    @PrimaryKey val id: Int = 0,
    val name: String,
    val steps: List<ScheduleStep>,
    val nextStepId: String,
    /** Unique for each visit to a step, including the next lap through a one-step loop. */
    val turnId: String = newId(),
) {
    val nextIndex: Int get() = steps.indexOfFirst { it.id == nextStepId }
    val nextStep: ScheduleStep? get() = steps.getOrNull(nextIndex)
    val followingStep: ScheduleStep? get() = nextStep?.let { steps[(nextIndex + 1) % steps.size] }
    val isValid: Boolean get() = name.isNotBlank() && nextStep != null && steps.distinctBy { it.id }.size == steps.size

    fun advanced(): WorkoutSchedule = followingStep?.let { copy(nextStepId = it.id, turnId = newId()) } ?: this

    /** Null when the workout belongs to an earlier turn, so finishing it can't advance the schedule twice. */
    fun advancedAfter(turnId: String?, templateId: String?): WorkoutSchedule? =
        if (turnId == this.turnId && nextStep?.templateId == templateId) advanced() else null

    fun selecting(stepId: String): WorkoutSchedule =
        if (stepId == nextStepId || steps.none { it.id == stepId }) this else copy(nextStepId = stepId, turnId = newId())

    companion object {
        /** Creates or edits the schedule. An edit keeps its place, or moves on to the first later step that still exists. */
        fun save(current: WorkoutSchedule?, name: String, steps: List<ScheduleStep>, startingStepId: String? = null): WorkoutSchedule {
            require(name.isNotBlank() && steps.isNotEmpty()) { "Give your schedule a name and add at least one template." }
            val next = if (current == null) {
                steps.firstOrNull { it.id == startingStepId }
            } else {
                val order = current.steps.drop(current.nextIndex) + current.steps.take(current.nextIndex)
                order.firstNotNullOfOrNull { old -> steps.firstOrNull { it.id == old.id } }
            } ?: steps.first()
            return WorkoutSchedule(
                name = name.trim(),
                steps = steps,
                nextStepId = next.id,
                turnId = current?.turnId?.takeIf { current.nextStep == next } ?: newId(),
            )
        }
    }
}
