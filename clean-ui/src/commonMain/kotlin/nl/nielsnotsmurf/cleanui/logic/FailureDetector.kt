package nl.nielsnotsmurf.cleanui.logic

import kotlin.math.abs
import kotlin.math.ceil

/**
 * Ends a set when the lifter has clearly stopped, on the web and in the Android app alike. It
 * only arms once a real range of motion (50 mm) has been seen, so it never stops a set before
 * the lifter has actually reached the bottom and top of a rep.
 *
 * - Failure: the handles stay within [STILL_MM] of one spot while out of the machine, e.g. a
 *   bench press stuck halfway. Measured as distance over time, not speed between two samples:
 *   the turnaround at the top or bottom of every rep (speed ~0 for a moment) and repeated
 *   samples never count as standing still.
 * - Done (AMRAP only): the handles are back at the bottom of the learned range.
 *
 * Nothing is shown during a grace period ([STALL_GRACE_SECONDS], [REST_GRACE_SECONDS]), so a
 * short pause between reps never brings up "Stopping in…". Only after it does the countdown
 * ([STALL_SECONDS] / [REST_SECONDS]) appear.
 *
 * With [stopAtBottom] false (normal rep sets) only the standing-still rule applies, as a safety
 * stop; resting at the bottom between reps doesn't end the set.
 *
 * Feed it every sample; [update] returns the seconds left before the stop (null when no
 * countdown shows) and [shouldStop] turns true once the set must end. The caller then sends the
 * trainer's stop/reset so the cables let go of the load.
 */
class FailureDetector(private val stopAtBottom: Boolean = true) {
    private var minPos = Float.MAX_VALUE
    private var maxPos = -Float.MAX_VALUE
    private var stillAt: Float? = null
    private var stillSince = 0L
    private var restSince: Long? = null

    var shouldStop = false
        private set

    fun reset() {
        minPos = Float.MAX_VALUE; maxPos = -Float.MAX_VALUE
        stillAt = null; stillSince = 0L; restSince = null; shouldStop = false
    }

    /** [position] is the furthest-out cable in mm, [nowMs] a monotonic clock. */
    fun update(position: Float, nowMs: Long): Int? {
        if (shouldStop) return 0
        minPos = minOf(minPos, position)
        maxPos = maxOf(maxPos, position)
        val range = maxPos - minPos
        val anchor = stillAt
        if (anchor == null || abs(position - anchor) > STILL_MM) { stillAt = position; stillSince = nowMs }
        if (range < MIN_RANGE_MM) { restSince = null; return null }

        val atBottom = position <= minPos + range * 0.05f && position - minPos < 10f
        restSince = if (atBottom && stopAtBottom) restSince ?: nowMs else null

        val stillFor = (nowMs - stillSince) / 1000f
        val restFor = restSince?.let { (nowMs - it) / 1000f }
        val stallLeft = if (stillFor >= STALL_GRACE_SECONDS) STALL_GRACE_SECONDS + STALL_SECONDS - stillFor else null
        val restLeft = if (restFor != null && restFor >= REST_GRACE_SECONDS) REST_GRACE_SECONDS + REST_SECONDS - restFor else null
        val left = listOfNotNull(stallLeft, restLeft).minOrNull() ?: return null
        if (left <= 0f) { shouldStop = true; return 0 }
        return ceil(left).toInt()
    }

    companion object {
        const val MIN_RANGE_MM = 50f
        /** Moving less than this from one spot counts as standing still. */
        const val STILL_MM = 15f
        /** Standing still this long before the countdown shows. */
        const val STALL_GRACE_SECONDS = 2f
        /** The countdown shown after the grace period. */
        const val STALL_SECONDS = 5f
        const val REST_GRACE_SECONDS = 1f
        const val REST_SECONDS = 2.5f
    }
}
