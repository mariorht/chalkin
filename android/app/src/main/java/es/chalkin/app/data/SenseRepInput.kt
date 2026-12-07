package es.chalkin.app.data

/** A single rep captured live from Chalkin Sense, ready to be persisted. */
data class SenseRepInput(
    val setIndex: Int,
    val repIndex: Int,
    val peakForceKg: Double? = null,
    val meanForceKg: Double? = null,
    val rfdKgS: Double? = null,
    val tutS: Double? = null,
    val durationS: Double? = null,
    val measuredAt: Long = System.currentTimeMillis(),
)
