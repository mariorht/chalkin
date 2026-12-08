package es.chalkin.app.workout

import es.chalkin.app.data.remote.WorkoutBlockDto
import es.chalkin.app.data.remote.WorkoutDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutTimerTest {
    private fun block(
        name: String = "Bloque",
        sets: Int = 1,
        reps: Int = 1,
        work: Int = 10,
        rest: Int = 0,
        setRest: Int = 0,
        blockRest: Int = 0,
    ) = WorkoutBlockDto(
        id = 1,
        position = 1,
        name = name,
        sets = sets,
        reps = reps,
        workSeconds = work,
        restSeconds = rest,
        setRestSeconds = setRest,
        restAfterSeconds = blockRest,
    )

    private fun workout(
        prep: Int = 10,
        blocks: List<WorkoutBlockDto>,
    ) = WorkoutDto(
        id = 1,
        name = "Test",
        prepSeconds = prep,
        blocks = blocks,
    )

    @Test
    fun `expands sets reps and rests in order`() {
        val steps = buildTimerSteps(
            workout(
                prep = 5,
                blocks = listOf(
                    block(sets = 2, reps = 3, work = 10, rest = 20, setRest = 60)
                ),
            )
        )

        assertEquals(
            listOf(
                TimerStepKind.PREP,
                TimerStepKind.WORK, TimerStepKind.REST,
                TimerStepKind.WORK, TimerStepKind.REST,
                TimerStepKind.WORK, TimerStepKind.SET_REST,
                TimerStepKind.WORK, TimerStepKind.REST,
                TimerStepKind.WORK, TimerStepKind.REST,
                TimerStepKind.WORK,
                TimerStepKind.DONE,
            ),
            steps.map { it.kind },
        )
        assertEquals(205, steps.sumOf { it.seconds })
        assertEquals(1, steps.first { it.kind == TimerStepKind.WORK }.setIndex)
        assertEquals(1, steps.first { it.kind == TimerStepKind.WORK }.repIndex)
    }

    @Test
    fun `adds block rest only between blocks and skips zero rests`() {
        val steps = buildTimerSteps(
            workout(
                prep = 0,
                blocks = listOf(
                    block(name = "A", reps = 2, work = 7, rest = 0, blockRest = 120),
                    block(name = "B", reps = 1, work = 10, rest = 0),
                ),
            )
        )

        assertEquals(TimerStepKind.WORK, steps[0].kind)
        assertEquals(TimerStepKind.WORK, steps[1].kind)
        assertEquals(TimerStepKind.BLOCK_REST, steps[2].kind)
        assertEquals(120, steps[2].seconds)
        assertTrue(steps[2].autoPause)
        assertEquals(TimerStepKind.PREP, steps[3].kind)
        assertEquals(INTER_BLOCK_PREP_SECONDS, steps[3].seconds)
        assertEquals("B", steps[3].block?.name)
        assertTrue(!steps[3].autoPause)
        assertEquals(TimerStepKind.WORK, steps[4].kind)
        assertEquals(TimerStepKind.DONE, steps.last().kind)
        assertEquals(154, steps.sumOf { it.seconds })
    }

    @Test
    fun `pauses before a block when there is no block rest`() {
        val steps = buildTimerSteps(
            workout(
                prep = 5,
                blocks = listOf(
                    block(name = "A", reps = 1, work = 10),
                    block(name = "B", reps = 1, work = 10),
                ),
            )
        )

        assertEquals(
            listOf(
                TimerStepKind.PREP,
                TimerStepKind.WORK,
                TimerStepKind.PREP,
                TimerStepKind.WORK,
                TimerStepKind.DONE,
            ),
            steps.map { it.kind },
        )
        assertEquals(5, steps[0].seconds)
        assertTrue(!steps[0].autoPause)
        assertEquals(INTER_BLOCK_PREP_SECONDS, steps[2].seconds)
        assertEquals("B", steps[2].block?.name)
        assertTrue(steps[2].autoPause)
    }

    @Test
    fun `formats countdown with tenths`() {
        assertEquals("00:10" to ".0", formatTimerClock(10_000))
        assertEquals("01:05" to ".5", formatTimerClock(65_500))
        assertEquals("00:00" to ".0", formatTimerClock(0))
    }

    @Test
    fun `duration rounds to minutes`() {
        assertEquals(10, workoutDurationMinutes(570))
        assertEquals(1, workoutDurationMinutes(40))
        assertTrue(workoutDurationMinutes(0) >= 0)
    }
}
