package es.chalkin.app.workout

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import es.chalkin.app.data.SenseRepInput
import es.chalkin.app.data.SessionRepository
import es.chalkin.app.data.remote.WorkoutDto
import es.chalkin.app.sense.SenseConnectionManager
import es.chalkin.app.sense.ble.SenseConnectionState
import es.chalkin.app.sense.ble.SenseProtocol
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WorkoutTimerState(
    val workout: WorkoutDto? = null,
    val sessionLocalId: Long? = null,
    val standalone: Boolean = false,
    val steps: List<TimerStep> = emptyList(),
    val index: Int = 0,
    val remainingMs: Long = 0,
    val running: Boolean = false,
    val finished: Boolean = false,
    val aborted: Boolean = false,
    val error: String? = null,
    val senseConnected: Boolean = false,
    val saving: Boolean = false,
) {
    val currentStep: TimerStep?
        get() = steps.getOrNull(index)

    val progress: Float
        get() = if (steps.size <= 1) 0f else index.toFloat() / (steps.size - 1)
}

@Singleton
class WorkoutTimerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessions: SessionRepository,
    private val sense: SenseConnectionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(WorkoutTimerState())
    val state: StateFlow<WorkoutTimerState> = _state.asStateFlow()

    private val _senseForce = MutableStateFlow(0.0)
    val senseForce: StateFlow<Double> = _senseForce.asStateFlow()

    private var tickerJob: Job? = null
    private var statusJob: Job? = null
    private var tone: ToneGenerator? = null
    private var loudTone: ToneGenerator? = null
    private var vibrator: Vibrator? = null

    private val blockStats = mutableMapOf<Int, WorkoutBlockStats>()
    private val savedBlocks = mutableSetOf<Int>()
    private var senseCapture = false
    private var senseSamples = mutableListOf<SenseProtocol.ForceSample>()
    private var lastBeepSecond = -1
    private var finishing = false

    init {
        scope.launch {
            sense.state.collect { connection ->
                _state.update {
                    it.copy(senseConnected = connection is SenseConnectionState.Connected)
                }
            }
        }
        scope.launch {
            sense.frames.collect { frame ->
                if (senseCapture) {
                    senseSamples.addAll(frame.samples)
                    frame.samples.lastOrNull()?.let { _senseForce.value = it.kg }
                }
            }
        }
    }

    fun start(workout: WorkoutDto, sessionLocalId: Long, standalone: Boolean) {
        stopInternal()
        finishing = false
        blockStats.clear()
        savedBlocks.clear()
        val steps = buildTimerSteps(workout)
        val first = steps.firstOrNull()
        _state.value = WorkoutTimerState(
            workout = workout,
            sessionLocalId = sessionLocalId,
            standalone = standalone,
            steps = steps,
            index = 0,
            remainingMs = (first?.seconds ?: 0) * 1000L,
            running = false,
            finished = false,
            aborted = false,
            senseConnected = sense.state.value is SenseConnectionState.Connected,
        )
        prepareAudio()
        startTicker()
        WorkoutTimerService.start(context)
    }

    fun toggle() {
        val current = _state.value
        if (current.finished || current.currentStep?.kind == TimerStepKind.DONE) return
        if (current.running) {
            stopSenseCapture()
            _state.update { it.copy(running = false) }
        } else {
            ensureAudio()
            val step = current.currentStep
            if (step?.isWork == true) startSenseCapture(step)
            _state.update { it.copy(running = true) }
        }
    }

    fun skip() {
        if (_state.value.finished) return
        completeStep(natural = false)
    }

    fun skipBlock() {
        val current = _state.value
        val step = current.currentStep ?: return
        if (step.kind == TimerStepKind.DONE) {
            finish(aborted = false)
            return
        }
        val blockIndex = step.blockIndex
        if (blockIndex < 0) {
            skip()
            return
        }
        stopSenseCapture()
        var nextIndex = current.index
        while (nextIndex < current.steps.size && current.steps[nextIndex].blockIndex == blockIndex) {
            nextIndex += 1
        }
        if (nextIndex >= current.steps.size) {
            finish(aborted = false)
            return
        }
        if (blockStats[blockIndex]?.completedReps ?: 0 > 0) {
            requestSave(blockIndex)
        }
        val next = current.steps[nextIndex]
        lastBeepSecond = -1
        if (next.isWork) startSenseCapture(next)
        cueTransition(next, false)
        _state.update {
            it.copy(
                index = nextIndex,
                remainingMs = next.seconds * 1000L,
                running = if (next.autoPause) false else it.running,
            )
        }
    }

    fun finish(aborted: Boolean) {
        if (finishing) return
        finishing = true
        stopSenseCapture()
        val snapshot = _state.value
        scope.launch {
            _state.update { it.copy(running = false, saving = true) }
            saveAllBlocks()
            if (snapshot.standalone) {
                snapshot.sessionLocalId?.let { sessions.finishSession(it) }
            }
            _state.update {
                it.copy(
                    running = false,
                    finished = true,
                    aborted = aborted,
                    saving = false,
                )
            }
            stopAudio()
            WorkoutTimerService.stop(context)
        }
    }

    fun dismissSummary() {
        stopInternal()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var lastTick = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(100)
                val now = SystemClock.elapsedRealtime()
                val delta = (now - lastTick).coerceAtMost(5_000)
                lastTick = now
                if (_state.value.running && !finishing) {
                    consume(delta)
                    cueCountdown()
                }
            }
        }
    }

    private fun consume(ms: Long) {
        var left = ms
        while (left > 0 && !finishing && _state.value.running) {
            val current = _state.value
            val step = current.currentStep ?: return
            if (step.kind == TimerStepKind.DONE) {
                finish(aborted = false)
                return
            }
            if (current.remainingMs > left) {
                if (step.isWork) addWorkTime(left)
                _state.update { it.copy(remainingMs = it.remainingMs - left) }
                left = 0
            } else {
                val used = current.remainingMs
                if (step.isWork) addWorkTime(used)
                left -= used
                _state.update { it.copy(remainingMs = 0) }
                completeStep(natural = true)
            }
        }
    }

    private fun completeStep(natural: Boolean) {
        val current = _state.value
        val step = current.currentStep ?: return

        if (step.isWork) {
            val stats = statsFor(step.blockIndex)
            if (natural) {
                stats.completedReps += 1
                if (step.repIndex == (step.block?.reps ?: 0)) {
                    stats.completedSets += 1
                }
                stopSenseCapture(step)
            } else {
                senseCapture = false
                senseSamples.clear()
            }
            val isLastRep = step.repIndex == (step.block?.reps ?: 0)
            val isLastSet = step.setIndex == (step.block?.sets ?: 0)
            if (natural && isLastRep && isLastSet) {
                requestSave(step.blockIndex)
            }
        }

        if (step.kind == TimerStepKind.DONE || current.index >= current.steps.lastIndex) {
            finish(aborted = false)
            return
        }

        val nextIndex = current.index + 1
        val next = current.steps[nextIndex]
        lastBeepSecond = -1
        if (next.isWork) startSenseCapture(next)
        cueTransition(next, natural)
        _state.update {
            it.copy(
                index = nextIndex,
                remainingMs = next.seconds * 1000L,
                // End of a block: stop and wait for the user to press play.
                running = if (next.autoPause) false else it.running,
            )
        }
        if (next.kind == TimerStepKind.DONE) {
            finish(aborted = false)
        }
    }

    private fun addWorkTime(ms: Long) {
        val step = _state.value.currentStep ?: return
        if (!step.isWork) return
        statsFor(step.blockIndex).actualWorkMs += ms.coerceAtLeast(0)
    }

    private fun statsFor(blockIndex: Int): WorkoutBlockStats =
        blockStats.getOrPut(blockIndex) { WorkoutBlockStats() }

    private fun startSenseCapture(step: TimerStep) {
        if (!_state.value.senseConnected || !step.isWork) return
        senseCapture = true
        senseSamples.clear()
    }

    private fun stopSenseCapture(step: TimerStep? = null) {
        if (!senseCapture) return
        senseCapture = false
        val values = senseSamples.mapNotNull { it.kg }
        if (step != null && step.isWork && values.isNotEmpty()) {
            val peak = values.maxOrNull() ?: 0.0
            val mean = values.average()
            val duration = if (senseSamples.size >= 2) {
                (senseSamples.last().tsMs - senseSamples.first().tsMs) / 1000.0
            } else {
                0.0
            }
            statsFor(step.blockIndex).senseReps += SenseRepInput(
                setIndex = step.setIndex,
                repIndex = step.repIndex,
                peakForceKg = peak,
                meanForceKg = mean,
                durationS = duration,
            )
        }
        senseSamples.clear()
    }

    private fun requestSave(blockIndex: Int) {
        scope.launch { saveBlock(blockIndex) }
    }

    private suspend fun saveBlock(blockIndex: Int) {
        if (savedBlocks.contains(blockIndex)) return
        val stats = blockStats[blockIndex] ?: return
        if (stats.completedReps <= 0) return
        val step = _state.value.steps.firstOrNull {
            it.isWork && it.blockIndex == blockIndex
        } ?: return
        val block = step.block ?: return
        val sessionLocalId = _state.value.sessionLocalId ?: return
        savedBlocks.add(blockIndex)

        try {
            val exerciseId = sessions.addExercise(
                sessionLocalId = sessionLocalId,
                exerciseType = block.exerciseType,
                sets = block.sets,
                reps = block.reps.toString(),
                weight = null,
                notes = block.notes,
                protocol = "${block.workSeconds}:${block.restSeconds}",
                edgeDepthMm = block.edgeDepthMm,
                hand = block.hand,
                grip = block.grip,
                addedWeightKg = block.addedWeightKg,
                bodyWeightKg = block.bodyWeightKg,
                workoutId = _state.value.workout?.id,
                workoutBlockId = block.id,
                workoutName = _state.value.workout?.name,
                completedSets = stats.completedSets,
                completedReps = stats.completedReps,
                actualWorkSeconds = (stats.actualWorkMs / 1000).toInt(),
            )
            if (stats.senseReps.isNotEmpty()) {
                sessions.addSenseReps(sessionLocalId, exerciseId, stats.senseReps)
            }
        } catch (error: Exception) {
            savedBlocks.remove(blockIndex)
            _state.update {
                it.copy(error = error.message ?: "No se pudo guardar el bloque")
            }
        }
    }

    private suspend fun saveAllBlocks() {
        blockStats.keys
            .filter { !savedBlocks.contains(it) }
            .forEach { saveBlock(it) }
    }

    private fun cueCountdown() {
        val current = _state.value
        val step = current.currentStep ?: return
        if (!current.running) return
        if (
            step.kind != TimerStepKind.WORK &&
            step.kind != TimerStepKind.REST &&
            step.kind != TimerStepKind.SET_REST &&
            step.kind != TimerStepKind.PREP
        ) {
            return
        }
        val seconds = current.remainingMs / 1000.0
        val whole = kotlin.math.ceil(seconds).toInt()
        if (whole in 1..3 && whole != lastBeepSecond) {
            lastBeepSecond = whole
            countdownBeep()
            vibrate(40)
        }
    }

    private fun cueTransition(next: TimerStep, phaseEnded: Boolean) {
        if (phaseEnded) {
            // Countdown reached zero: two standard beeps, the second one
            // longer, so it is clearly audible on every device.
            playTone(ToneGenerator.TONE_PROP_BEEP, durationMs = 220, loud = true)
            scope.launch {
                delay(260)
                playTone(ToneGenerator.TONE_PROP_BEEP, durationMs = 450, loud = true)
            }
            vibrate(150)
            return
        }
        playTone(if (next.isWork) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP)
        vibrate(if (next.isWork) 90 else 60)
    }

    private fun countdownBeep() =
        playTone(ToneGenerator.TONE_PROP_BEEP, durationMs = 120, loud = true)

    private fun playTone(
        toneType: Int,
        durationMs: Int = 100,
        loud: Boolean = false,
    ): Boolean = runCatching {
        val source = if (loud) loudTone else tone
        source?.startTone(toneType, durationMs) == true
    }.getOrDefault(false)

    private fun vibrate(ms: Long) {
        if (vibrator?.hasVibrator() != true) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(ms)
            }
        }
    }

    private fun prepareAudio() {
        runCatching { tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80) }
        runCatching { loudTone = ToneGenerator(AudioManager.STREAM_MUSIC, 90) }
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun ensureAudio() {
        if (tone == null || loudTone == null) prepareAudio()
    }

    private fun stopAudio() {
        runCatching { tone?.release() }
        tone = null
        runCatching { loudTone?.release() }
        loudTone = null
    }

    private fun stopInternal() {
        tickerJob?.cancel()
        tickerJob = null
        finishing = false
        senseCapture = false
        senseSamples.clear()
        stopAudio()
        WorkoutTimerService.stop(context)
        _state.value = WorkoutTimerState()
    }
}
