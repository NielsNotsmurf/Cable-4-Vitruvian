package nl.nielsnotsmurf.cleanui.logic

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FailureDetectorTest {

    @Test
    fun `standing still before a full rep never stops the set`() {
        val d = FailureDetector()
        var t = 0L
        repeat(100) { d.update(30f, t); t += 100 }
        assertFalse(d.shouldStop)
    }

    @Test
    fun `stuck halfway after reps stops after the grace and five seconds`() {
        val d = FailureDetector()
        var t = 0L
        // Two reps of 400 mm.
        repeat(2) {
            for (p in 0..40) { d.update(p * 10f, t); t += 50 }
            for (p in 40 downTo 0) { d.update(p * 10f, t); t += 50 }
        }
        for (p in 0..20) { d.update(p * 10f, t); t += 50 }
        // Failure at 200 mm: no movement. Nothing shows during the grace period.
        repeat(19) { assertNull(d.update(200f, t)); t += 100 }
        repeat(46) { d.update(200f, t); t += 100 }
        assertFalse(d.shouldStop)
        repeat(10) { d.update(200f, t); t += 100 }
        assertTrue(d.shouldStop)
    }

    @Test
    fun `moving again resets the countdown`() {
        val d = FailureDetector()
        var t = 0L
        for (p in 0..40) { d.update(p * 10f, t); t += 50 }
        repeat(30) { d.update(300f, t); t += 100 }
        d.update(250f, t); t += 100
        for (p in 25 downTo 10) { d.update(p * 10f, t); t += 50 }
        repeat(30) { d.update(100f, t); t += 100 }
        assertFalse(d.shouldStop)
    }

    @Test
    fun `normal sets ignore a short pause at the bottom but stop after seven still seconds`() {
        val d = FailureDetector(stopAtBottom = false)
        var t = 0L
        for (p in 0..40) { d.update(p * 10f, t); t += 50 }
        for (p in 40 downTo 0) { d.update(p * 10f, t); t += 50 }
        repeat(60) { d.update(0f, t); t += 100 }
        assertFalse(d.shouldStop)
        repeat(15) { d.update(0f, t); t += 100 }
        assertTrue(d.shouldStop)
    }

    @Test
    fun `slow reps with pauses at the turnarounds never show the countdown`() {
        val d = FailureDetector(stopAtBottom = false)
        var t = 0L
        repeat(6) {
            // Slow Echo-style rep: 3 s up, a 1.5 s hold at the top, 3 s down, a 1.5 s pause at the
            // bottom, with repeated (stale) samples in between.
            for (p in 0..30) { assertNull(d.update(p * 10f, t)); t += 100; assertNull(d.update(p * 10f, t)) }
            repeat(15) { assertNull(d.update(300f, t)); t += 100 }
            for (p in 30 downTo 0) { assertNull(d.update(p * 10f, t)); t += 100 }
            repeat(15) { assertNull(d.update(0f, t)); t += 100 }
        }
        assertFalse(d.shouldStop)
    }
}
