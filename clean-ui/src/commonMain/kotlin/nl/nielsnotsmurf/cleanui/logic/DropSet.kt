package nl.nielsnotsmurf.cleanui.logic

import nl.nielsnotsmurf.cleanui.model.WeightUnit

/**
 * Old School drop sets: when the lifter fails a rep (the handles rest at the bottom or stall, the
 * shared [FailureDetector]), the load per cable drops by a fixed amount and the set carries on.
 */
object DropSet {
    const val MAX_DROPS = 5
    private const val KG_PER_LB = 0.45359237f
    private val KG = listOf(0f, 1f, 2f, 2.5f, 5f)
    private val LB = listOf(0f, 2f, 5f, 10f, 15f)

    fun options(unit: WeightUnit): List<Float> = if (unit == WeightUnit.LB) LB else KG

    fun label(index: Int, unit: WeightUnit): String {
        val v = options(unit).getOrElse(index) { 0f }
        if (v == 0f) return "Off"
        val n = if (v % 1f == 0f) v.toInt().toString() else v.toString()
        return n + if (unit == WeightUnit.LB) " lb" else " kg"
    }

    /** The drop per cable in kg; 0 = drop sets off. */
    fun dropKg(index: Int, unit: WeightUnit): Float {
        val v = options(unit).getOrElse(index) { 0f }
        return if (unit == WeightUnit.LB) v * KG_PER_LB else v
    }

    /** The load after a drop, or null when it would go below 1 kg or the drops are used up. */
    fun next(currentKg: Float, dropKg: Float, dropsDone: Int): Float? {
        if (dropKg <= 0f || dropsDone >= MAX_DROPS) return null
        val n = currentKg - dropKg
        return if (n >= 1f) n else null
    }
}
