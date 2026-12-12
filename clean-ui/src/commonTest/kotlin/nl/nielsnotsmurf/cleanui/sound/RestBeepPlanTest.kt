package nl.nielsnotsmurf.cleanui.sound

import kotlin.test.Test
import kotlin.test.assertEquals
import nl.nielsnotsmurf.cleanui.platform.formatClock

class RestBeepPlanTest {
    @Test fun longRestQueuesTicksThreeSecondsBeforeEnd() =
        assertEquals(Sfx.REST_END to 57_000L, CleanSounds.restBeepPlan(60_000L))

    @Test fun exactlyThreeSecondsStartsNow() =
        assertEquals(Sfx.REST_END to 0L, CleanSounds.restBeepPlan(3_000L))

    @Test fun shortRestOnlyGetsFinalBeepAtEnd() =
        assertEquals(Sfx.REST_OVER to 2_000L, CleanSounds.restBeepPlan(2_000L))

    @Test fun ninetyAndTwoHundredTwentySecondRestsQueueAtEndMinusThree() {
        assertEquals(Sfx.REST_END to 87_000L, CleanSounds.restBeepPlan(90_000L))
        assertEquals(Sfx.REST_END to 117_000L, CleanSounds.restBeepPlan(120_000L))
    }

    @Test fun restClockShowsOneMinuteThirty() {
        assertEquals("1:00", formatClock(60))
        assertEquals("1:30", formatClock(90))
        assertEquals("2:00", formatClock(120))
    }
}
