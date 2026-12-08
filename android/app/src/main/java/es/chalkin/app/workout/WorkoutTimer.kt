package es.chalkin.app.workout

import es.chalkin.app.data.SenseRepInput
import es.chalkin.app.data.remote.WorkoutBlockDto
import es.chalkin.app.data.remote.WorkoutDto

enum class TimerStepKind {
    PREP,
    WORK,
    REST,
    SET_REST,
    BLOCK_REST,
    DONE,
}

data class TimerStep(
    val kind: TimerStepKind,
    val seconds: Int,
    val blockIndex: Int = -1,
    val block: WorkoutBlockDto? = null,
    val setIndex: Int = 0,
    val repIndex: Int = 0,
    val nextBlockName: String? = null,
    val autoPause: Boolean = false,
) {
    val isWork: Boolean get() = kind == TimerStepKind.WORK
}

const val INTER_BLOCK_PREP_SECONDS = 10

data class WorkoutBlockStats(
    var completedSets: Int = 0,
    var completedReps: Int = 0,
    var actualWorkMs: Long = 0,
    val senseReps: MutableList<SenseRepInput> = mutableListOf(),
)

fun buildTimerSteps(workout: WorkoutDto): List<TimerStep> {
    val result = mutableListOf<TimerStep>()
    if (workout.prepSeconds > 0) {
        result += TimerStep(
            kind = TimerStepKind.PREP,
            seconds = workout.prepSeconds,
        )
    }

    workout.blocks.forEachIndexed { blockIndex, block ->
        // After the automatic pause at the end of a block, the next block
        // starts with a short preparation countdown.
        if (blockIndex > 0) {
            val previousRest = workout.blocks[blockIndex - 1]
                .restAfterSeconds.coerceAtLeast(0)
            result += TimerStep(
                kind = TimerStepKind.PREP,
                seconds = INTER_BLOCK_PREP_SECONDS,
                blockIndex = blockIndex,
                block = block,
                autoPause = previousRest == 0,
            )
        }
        val sets = block.sets.coerceAtLeast(1)
        val reps = block.reps.coerceAtLeast(1)
        val work = block.workSeconds.coerceAtLeast(1)
        val rest = block.restSeconds.coerceAtLeast(0)
        val setRest = block.setRestSeconds.coerceAtLeast(0)
        val blockRest = block.restAfterSeconds.coerceAtLeast(0)
        val isLastBlock = blockIndex == workout.blocks.lastIndex
        val nextBlockName = workout.blocks.getOrNull(blockIndex + 1)?.name

        for (setIndex in 1..sets) {
            for (repIndex in 1..reps) {
                result += TimerStep(
                    kind = TimerStepKind.WORK,
                    seconds = work,
                    blockIndex = blockIndex,
                    block = block,
                    setIndex = setIndex,
                    repIndex = repIndex,
                )

                if (repIndex < reps && rest > 0) {
                    result += TimerStep(
                        kind = TimerStepKind.REST,
                        seconds = rest,
                        blockIndex = blockIndex,
                        block = block,
                        setIndex = setIndex,
                        repIndex = repIndex,
                    )
                } else if (repIndex == reps && setIndex < sets && setRest > 0) {
                    result += TimerStep(
                        kind = TimerStepKind.SET_REST,
                        seconds = setRest,
                        blockIndex = blockIndex,
                        block = block,
                        setIndex = setIndex,
                        repIndex = repIndex,
                    )
                } else if (
                    repIndex == reps &&
                    setIndex == sets &&
                    !isLastBlock &&
                    blockRest > 0
                ) {
                    result += TimerStep(
                        kind = TimerStepKind.BLOCK_REST,
                        seconds = blockRest,
                        blockIndex = blockIndex,
                        block = block,
                        setIndex = setIndex,
                        repIndex = repIndex,
                        nextBlockName = nextBlockName,
                        autoPause = true,
                    )
                }
            }
        }
    }

    result += TimerStep(kind = TimerStepKind.DONE, seconds = 0)
    return result
}

fun TimerStep.phaseLabel(): String = when (kind) {
    TimerStepKind.PREP -> "Preparación"
    TimerStepKind.WORK -> "Trabajo"
    TimerStepKind.REST -> "Descanso"
    TimerStepKind.SET_REST -> "Descanso entre series"
    TimerStepKind.BLOCK_REST -> "Descanso entre bloques"
    TimerStepKind.DONE -> "Completado"
}

fun TimerStep.title(): String = when (kind) {
    TimerStepKind.PREP -> "Preparación"
    TimerStepKind.WORK -> block?.name ?: "Trabajo"
    TimerStepKind.REST, TimerStepKind.SET_REST -> "Descanso"
    TimerStepKind.BLOCK_REST -> "Descanso entre bloques"
    TimerStepKind.DONE -> "Entrenamiento completado"
}

fun formatTimerClock(remainingMs: Long): Pair<String, String> {
    val totalSeconds = (remainingMs.coerceAtLeast(0) / 1000.0)
    val totalMinutes = (totalSeconds / 60).toInt()
    val seconds = totalSeconds - totalMinutes * 60
    val whole = seconds.toInt()
    val tenth = ((seconds - whole) * 10).toInt().coerceIn(0, 9)
    if (totalMinutes >= 60) {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return "${hours}:${minutes.toString().padStart(2, '0')}:${whole.toString().padStart(2, '0')}" to ""
    }
    return "${totalMinutes.toString().padStart(2, '0')}:${whole.toString().padStart(2, '0')}" to ".$tenth"
}

fun workoutDurationMinutes(seconds: Int): Int =
    ((seconds.coerceAtLeast(0) + 30) / 60)
