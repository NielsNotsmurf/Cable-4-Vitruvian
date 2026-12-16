package nl.nielsnotsmurf.cleanui.logic

import nl.nielsnotsmurf.cleanui.model.WeightUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DropSetTest {
    @Test fun dropsUntilLimit() {
        assertEquals(15f, DropSet.next(20f, 5f, 0))
        assertNull(DropSet.next(20f, 5f, DropSet.MAX_DROPS))
        assertNull(DropSet.next(4f, 5f, 0))
        assertNull(DropSet.next(20f, 0f, 0))
    }

    @Test fun poundsConvert() {
        assertEquals("5 lb", DropSet.label(2, WeightUnit.LB))
        assertEquals(2.2679f, DropSet.dropKg(2, WeightUnit.LB), 0.001f)
        assertEquals("Off", DropSet.label(0, WeightUnit.KG))
    }
}
