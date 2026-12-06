// Chalkin Sense — métricas (port de sdk/js/metrics.js)
// Licencia: GPL-3.0
package es.chalkin.app.sense.domain

import kotlin.math.abs

/** Fuerza (kg) a partir de la cual empieza a contar un pull. */
const val PULL_THRESHOLD_KG = 2.0
/** Fuerza (kg) por debajo de la cual se considera que el pull ha terminado. */
const val RELEASE_THRESHOLD_KG = 1.0
/** Ventana deslizante de la gráfica y del pico, en milisegundos. */
const val WINDOW_MS = 6_000L
/** Ventana de cálculo del RFD, en milisegundos. */
const val RFD_WINDOW_MS = 200L

data class WindowSample(
    val tMs: Long,
    val kg: Double,
    val tsMs: Long,
)

data class PullEnd(
    val peakKg: Double,
    val meanKg: Double,
    val rfdKgS: Double,
    val tutS: Double,
    val durationS: Double,
)

data class MetricsSnapshot(
    val active: Boolean = false,
    val peakKg: Double = 0.0,
    val meanKg: Double = 0.0,
    val rfdKgS: Double = 0.0,
    val rfdMaxKgS: Double = 0.0,
    val tutS: Double = 0.0,
    val durationS: Double = 0.0,
    val rateHz: Double = 0.0,
    val sampleCount: Int = 0,
    val lostPackets: Int = 0,
    val pullEnded: PullEnd? = null,
) {
    companion object {
        val EMPTY = MetricsSnapshot()
    }
}

/**
 * Acumulador de métricas. Reproduce las reglas del SDK JS:
 * umbral de pull 2,0 kg, suelta 1,0 kg, ventana de 6 s y RFD en 200 ms.
 * No asume una tasa de muestreo fija: usa el timestamp de cada muestra.
 */
class ForceMetrics(
    private val pullThresholdKg: Double = PULL_THRESHOLD_KG,
    private val releaseThresholdKg: Double = RELEASE_THRESHOLD_KG,
    private val windowMs: Long = WINDOW_MS,
    private val rfdWindowMs: Long = RFD_WINDOW_MS,
) {
    private val window = ArrayDeque<WindowSample>()

    private var baseTs: Long? = null
    private var lastTs: Long? = null
    private var lostPackets = 0

    private var active = false
    private var pullStart: Long? = null
    private var pullLastKg = 0.0
    private var pullLastT = 0L
    private var pullRfd = 0.0
    private var pullPeak = 0.0
    private var tut = 0.0
    private var rfdMax = 0.0
    private var pullSum = 0.0
    private var pullCount = 0

    fun reset() {
        window.clear()
        baseTs = null
        lastTs = null
        lostPackets = 0
        active = false
        pullStart = null
        pullLastKg = 0.0
        pullLastT = 0L
        pullRfd = 0.0
        pullPeak = 0.0
        tut = 0.0
        rfdMax = 0.0
        pullSum = 0.0
        pullCount = 0
    }

    fun addLostPackets(n: Int) {
        if (n > 0) lostPackets += n
    }

    fun addSample(tsMs: Long, kg: Double): MetricsSnapshot {
        val base = baseTs
        if (base == null) {
            baseTs = tsMs
            lastTs = tsMs
        }

        val last = lastTs ?: tsMs
        if (tsMs < last) {
            window.clear()
            baseTs = tsMs
            lastTs = tsMs
            window.add(WindowSample(0L, kg, tsMs))
            return snapshot(null)
        }

        val t = tsMs - (baseTs ?: tsMs)
        window.add(WindowSample(t, kg, tsMs))
        lastTs = tsMs

        val lastT = window.last().tMs
        if (lastT > windowMs) {
            val cutoff = lastT - windowMs
            while (window.isNotEmpty() && window.first().tMs < cutoff) {
                window.removeFirst()
            }
        }

        var pullEnded: PullEnd? = null

        if (kg > pullThresholdKg) {
            if (!active) {
                active = true
                pullStart = t
                pullRfd = 0.0
                pullPeak = kg
                pullLastKg = kg
                pullLastT = t
                pullSum = kg
                pullCount = 1
                tut = 0.0
            } else {
                val start = pullStart ?: t
                val dt = (t - pullLastT) / 1000.0
                if (t - start <= rfdWindowMs && dt > 0) {
                    val slope = (kg - pullLastKg) / dt
                    if (slope > pullRfd) pullRfd = slope
                }
                tut = (t - start) / 1000.0
                pullLastKg = kg
                pullLastT = t
                if (kg > pullPeak) pullPeak = kg
                if (kg > releaseThresholdKg) {
                    pullSum += kg
                    pullCount += 1
                }
            }
        } else if (active && kg < releaseThresholdKg) {
            val start = pullStart ?: t
            pullEnded = PullEnd(
                peakKg = pullPeak,
                meanKg = if (pullCount > 0) pullSum / pullCount else 0.0,
                rfdKgS = pullRfd,
                tutS = tut,
                durationS = (t - start) / 1000.0,
            )
            active = false
            pullStart = null
            pullLastKg = 0.0
            pullLastT = 0L
            pullRfd = 0.0
            pullPeak = 0.0
            tut = 0.0
            pullSum = 0.0
            pullCount = 0
        }

        if (pullRfd > rfdMax) rfdMax = pullRfd

        return snapshot(pullEnded)
    }

    fun get(): MetricsSnapshot = snapshot(null)

    fun samples(): List<WindowSample> = window.toList()

    private fun snapshot(pullEnded: PullEnd?): MetricsSnapshot {
        var peak = 0.0
        var sum = 0.0
        window.forEach { sample ->
            if (sample.kg > peak) peak = sample.kg
            sum += sample.kg
        }
        val n = window.size
        val durationS = if (n > 0) {
            (window.last().tMs - window.first().tMs) / 1000.0
        } else {
            0.0
        }
        return MetricsSnapshot(
            active = active,
            peakKg = peak,
            meanKg = if (n > 0) sum / n else 0.0,
            rfdKgS = if (active) pullRfd else rfdMax,
            rfdMaxKgS = rfdMax,
            tutS = tut,
            durationS = durationS,
            rateHz = if (durationS > 0.0) (n - 1) / durationS else 0.0,
            sampleCount = n,
            lostPackets = lostPackets,
            pullEnded = pullEnded,
        )
    }

    @Suppress("unused")
    private fun almostEqual(a: Double, b: Double) = abs(a - b) < 1e-9
}
