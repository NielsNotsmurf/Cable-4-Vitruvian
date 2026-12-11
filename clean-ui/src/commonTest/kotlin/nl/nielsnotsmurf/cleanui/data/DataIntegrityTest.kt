package nl.nielsnotsmurf.cleanui.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import nl.nielsnotsmurf.cleanui.logic.Routine
import nl.nielsnotsmurf.cleanui.logic.Progression
import nl.nielsnotsmurf.cleanui.model.OneRepMax
import nl.nielsnotsmurf.cleanui.model.OneRepMaxSource
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals

private class MemoryStore : KeyValueStore {
    private val state = MutableStateFlow<Map<String, Any>>(emptyMap())
    override val data: Flow<Map<String, Any>> get() = state
    override suspend fun edit(block: (MutableMap<String, Any>) -> Unit) {
        val m = state.value.toMutableMap()
        block(m)
        state.value = m
    }
}

private fun store() = CleanUiStore(MemoryStore()) { null }

/** Export -> file -> import must give back everything, with every value on the right profile and exercise. */
class DataIntegrityTest {
    private val bench = "a1b2c3d4-0000-4000-8000-000000000001"
    private val squat = "a1b2c3d4-0000-4000-8000-000000000002"

    private suspend fun filled(): CleanUiStore {
        val s = store()
        s.saveOneRepMax("niels", bench, OneRepMax(80f, OneRepMaxSource.BENCHMARK, 111L))
        s.saveOneRepMax("niels", squat, OneRepMax(120f, OneRepMaxSource.MANUAL, 222L))
        s.saveOneRepMax("anna", bench, OneRepMax(40f, OneRepMaxSource.MANUAL, 333L))
        s.saveExerciseOneRepMax("niels", bench, 82.5f)
        s.setLastPercent(bench, 70)
        s.setDefaultSets(4); s.setDefaultPercent(65); s.setDefaultRest(120); s.setWarmupReps(2)
        s.setDefaultAmrap(true); s.setUiSounds(false); s.setLedScheme(3); s.setOnboarded(true)
        s.setPinHash("niels", "hash"); s.setTourStatus("niels", "done:5"); s.setLastAccount("niels")
        s.saveRoutines(listOf(Routine("r1", "Push", listOf(bench, squat), overridesKg = mapOf("niels::$bench" to 30f), progression = Progression.OFF)))
        return s
    }

    @Test
    fun fullExportImportRestoresEverythingOnTheSameIds() = runTest {
        val source = filled()
        val file = PersonalData.encode(source.snapshot(), "android", null, 1L)
        val target = store()
        target.restore(PersonalData.decode(file)!!.clean)

        assertEquals(source.snapshot(), target.snapshot())
        val orms = target.storedOneRepMaxes.first()
        assertEquals(OneRepMax(80f, OneRepMaxSource.BENCHMARK, 111L), orms["niels"]?.get(bench))
        assertEquals(OneRepMax(120f, OneRepMaxSource.MANUAL, 222L), orms["niels"]?.get(squat))
        assertEquals(OneRepMax(40f, OneRepMaxSource.MANUAL, 333L), orms["anna"]?.get(bench))
        assertEquals(82.5f, target.exerciseOneRepMaxes.first()["niels"]?.get(bench))
        assertEquals(70, target.lastPercent(bench).first())
        assertEquals(4, target.defaultSets.first())
        assertEquals(65, target.defaultPercent.first())
        assertEquals(setOf("r1"), target.routines.first().map { it.id }.toSet())
    }

    @Test
    fun remappingProfilesKeepsEachOneRepMaxOnItsExercise() = runTest {
        val source = filled()
        val clean = PersonalData.remap(source.snapshot(), mapOf("niels" to "n2", "anna" to "a2"))
        val target = store()
        target.restore(clean)
        val orms = target.storedOneRepMaxes.first()
        assertEquals(80f, orms["n2"]?.get(bench)?.kg)
        assertEquals(120f, orms["n2"]?.get(squat)?.kg)
        assertEquals(40f, orms["a2"]?.get(bench)?.kg)
        assertEquals(null, orms["niels"])
        assertEquals(mapOf("n2::$bench" to 30f), target.routines.first().single().overridesKg)
        assertEquals(setOf("n2"), target.pinHashes.first().keys)
    }

    @Test
    fun importKeepsRoutinesMadeHereAndLetsTheFileWinOnSameId() = runTest {
        val file = store()
        file.saveRoutines(listOf(Routine("r1", "Push (file)", listOf(bench)), Routine("r2", "Pull", listOf(squat))))
        val here = store()
        here.saveRoutines(listOf(Routine("r1", "Push (old)", listOf(bench)), Routine("r3", "Legs", listOf(squat))))

        here.restore(file.snapshot())

        val names = here.routines.first().associate { it.id to it.name }
        assertEquals(mapOf("r3" to "Legs", "r1" to "Push (file)", "r2" to "Pull"), names)
    }

    @Test
    fun importWithoutRoutinesLeavesLocalRoutinesAndOtherSettings() = runTest {
        val here = filled()
        here.restore(mapOf("default_sets" to 5))
        assertEquals(5, here.defaultSets.first())
        assertEquals(1, here.routines.first().size)
        assertEquals(80f, here.storedOneRepMaxes.first()["niels"]?.get(bench)?.kg)
    }
}
