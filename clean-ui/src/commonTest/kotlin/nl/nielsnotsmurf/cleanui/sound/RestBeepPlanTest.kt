package nl.nielsnotsmurf.cleanui.sound

import kotlin.test.Test
import kotlin.test.assertEquals

class RestBeepPlanTest {
    @Test fun longRestQueuesTicksThreeSecondsBeforeEnd() =
        assertEquals(Sfx.REST_END to 57_000L, CleanSounds.restBeepPlan(60_000L))

    @Test fun exactlyThreeSecondsStartsNow() =
        assertEquals(Sfx.REST_END to 0L, CleanSounds.restBeepPlan(3_000L))

    @Test fun shortRestOnlyGetsFinalBeepAtEnd() =
        assertEquals(Sfx.REST_OVER to 2_000L, CleanSounds.restBeepPlan(2_000L))
}
