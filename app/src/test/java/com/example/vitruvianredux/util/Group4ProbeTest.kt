package com.example.vitruvianredux.util

import nl.nielsnotsmurf.cleanui.trainer.TrainerProtocol
import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class Group4ProbeTest {
    private fun oldSchool(): ByteArray =
        TrainerProtocol.programParams(3, 0, false, TrainerProtocol.Profile.OLD_SCHOOL, 5f, 0f)

    @Test
    fun `old school values leave the frame unchanged`() {
        val base = oldSchool()
        assertContentEquals(base, Group4Probe.applyGroup4(base, Group4Probe.presets[0].second))
    }

    @Test
    fun `only bytes 0x48 to 0x4F change and match the eccentric only group`() {
        val base = oldSchool()
        val out = Group4Probe.applyGroup4(base, Group4Probe.presets[1].second)
        for (i in base.indices) {
            if (i !in 0x48..0x4F) assertEquals(base[i], out[i], "byte $i")
        }
        assertEquals("9C FF CE FF 00 00 A0 41", Group4Probe.group4Hex(out))
    }

    @Test
    fun `speed only and range only change the expected fields`() {
        val base = oldSchool()
        assertEquals("FC FE 92 FF 00 00 A0 41", Group4Probe.group4Hex(Group4Probe.applyGroup4(base, Group4Probe.presets[2].second)))
        assertEquals("9C FF CE FF 00 00 00 00", Group4Probe.group4Hex(Group4Probe.applyGroup4(base, Group4Probe.presets[3].second)))
    }

    @Test
    fun `values are clamped to safe limits`() {
        val c = Group4Probe.Config(100000, -100000, 500f, 99f, 1).sanitized()
        assertEquals(32767, c.lower)
        assertEquals(-32768, c.upper)
        assertEquals(100f, c.kgPerSecond)
        assertEquals(Group4Probe.MAX_WEIGHT_KG, c.weightKg)
        assertEquals(Group4Probe.MIN_WAIT_S, c.waitSeconds)
    }
}
