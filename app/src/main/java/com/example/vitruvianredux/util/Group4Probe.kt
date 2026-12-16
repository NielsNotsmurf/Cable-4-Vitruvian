package com.example.vitruvianredux.util

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Experiment support for the Protocol Tester: take the normal Old School program frame and
 * change only profile group 4 (frame bytes 0x48..0x4F: int16 lower, int16 upper, float32 kg/s,
 * little-endian). What the three numbers do is not documented; this exists to find out by
 * comparing the load and position the trainer reports for different values.
 */
object Group4Probe {
    const val FRAME_SIZE = 96
    const val GROUP4_OFFSET = 0x48
    const val GROUP4_SIZE = 8

    /** Old School's own group 4, used as the control run. */
    const val OLD_SCHOOL_LOWER = -260
    const val OLD_SCHOOL_UPPER = -110
    const val OLD_SCHOOL_KG_PER_S = 0f

    const val MIN_WEIGHT_KG = 1f
    const val MAX_WEIGHT_KG = 20f
    const val MIN_WAIT_S = 10
    const val MAX_WAIT_S = 60

    data class Config(
        val lower: Int = OLD_SCHOOL_LOWER,
        val upper: Int = OLD_SCHOOL_UPPER,
        val kgPerSecond: Float = OLD_SCHOOL_KG_PER_S,
        val weightKg: Float = 5f,
        val waitSeconds: Int = 30
    ) {
        /** Same values, forced into what the frame and the safety limits allow. */
        fun sanitized() = copy(
            lower = lower.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()),
            upper = upper.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()),
            kgPerSecond = if (kgPerSecond.isFinite()) kgPerSecond.coerceIn(0f, 100f) else 0f,
            weightKg = if (weightKg.isFinite()) weightKg.coerceIn(MIN_WEIGHT_KG, MAX_WEIGHT_KG) else MIN_WEIGHT_KG,
            waitSeconds = waitSeconds.coerceIn(MIN_WAIT_S, MAX_WAIT_S)
        )

        val label: String get() = "$lower/$upper/${"%.1f".format(Locale.US, kgPerSecond)}"
    }

    /** The four runs the experiment starts with. */
    val presets: List<Pair<String, Config>> = listOf(
        "Old School" to Config(-260, -110, 0f),
        "Combination" to Config(-100, -50, 20f),
        "Speed only" to Config(-260, -110, 20f),
        "Range only" to Config(-100, -50, 0f)
    )

    data class Sample(
        val tMs: Long,
        val loadA: Float,
        val loadB: Float,
        val positionA: Float,
        val positionB: Float
    )

    data class Run(
        val number: Int,
        val config: Config,
        val frameHex: String,
        val samples: List<Sample>,
        val disconnected: Boolean
    )

    /** A copy of [frame] with bytes 0x48..0x4F replaced; everything else is untouched. */
    fun applyGroup4(frame: ByteArray, config: Config): ByteArray {
        require(frame.size == FRAME_SIZE) { "Program frame must be $FRAME_SIZE bytes" }
        val c = config.sanitized()
        val out = frame.copyOf()
        val b = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        b.putShort(GROUP4_OFFSET, c.lower.toShort())
        b.putShort(GROUP4_OFFSET + 2, c.upper.toShort())
        b.putFloat(GROUP4_OFFSET + 4, c.kgPerSecond)
        return out
    }

    fun hex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }

    fun group4Hex(frame: ByteArray): String =
        hex(frame.copyOfRange(GROUP4_OFFSET, GROUP4_OFFSET + GROUP4_SIZE))

    private data class Stats(
        val count: Int,
        val peakA: Float,
        val peakB: Float,
        val meanTotal: Float,
        val posMin: Float,
        val posMax: Float
    )

    private fun stats(samples: List<Sample>): Stats? {
        if (samples.isEmpty()) return null
        val positions = samples.flatMap { listOf(it.positionA, it.positionB) }
        return Stats(
            count = samples.size,
            peakA = samples.maxOf { it.loadA },
            peakB = samples.maxOf { it.loadB },
            meanTotal = samples.map { it.loadA + it.loadB }.average().toFloat(),
            posMin = positions.min(),
            posMax = positions.max()
        )
    }

    /** Side-by-side summary of all runs, then the raw samples of each run. */
    fun formatComparison(runs: List<Run>): String = buildString {
        if (runs.isEmpty()) return@buildString
        appendLine("─── GROUP 4 EXPERIMENT (Old School base, bytes 0x48-0x4F) ───")
        appendLine()
        appendLine("Run | lower/upper/kg-s | kg/cable | samples | peak A | peak B | mean A+B | pos min..max (mm) | disconnected")
        runs.forEach { r ->
            val s = stats(r.samples)
            val cols = if (s == null) {
                "0 | - | - | - | -"
            } else {
                "${s.count} | ${f(s.peakA)} | ${f(s.peakB)} | ${f(s.meanTotal)} | ${f(s.posMin)}..${f(s.posMax)}"
            }
            appendLine("#${r.number} | ${r.config.label} | ${f(r.config.weightKg)} | $cols | ${if (r.disconnected) "YES" else "no"}")
        }
        appendLine()
        runs.forEach { r ->
            appendLine("Run #${r.number} frame: ${r.frameHex}")
            appendLine("Run #${r.number} samples (t_ms,loadA,loadB,posA,posB):")
            r.samples.forEach {
                appendLine("${it.tMs},${f(it.loadA)},${f(it.loadB)},${f(it.positionA)},${f(it.positionB)}")
            }
            appendLine()
        }
    }

    private fun f(v: Float) = "%.1f".format(Locale.US, v)
}
