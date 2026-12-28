package nl.nielsnotsmurf.cleanui.data

import nl.nielsnotsmurf.cleanui.logic.ExerciseSettings
import nl.nielsnotsmurf.cleanui.logic.Routine
import nl.nielsnotsmurf.cleanui.model.ExerciseCard
import nl.nielsnotsmurf.cleanui.model.HistoryEntry
import nl.nielsnotsmurf.cleanui.model.Lifter
import nl.nielsnotsmurf.cleanui.model.TrainingMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhoenixDataTest {
    private val bench = ExerciseCard("b5d0f3d1-994b-4589-9d2b-b3f36f1412c7", "Bench Press ", "CHEST", "BAR", isFavorite = true)
    private val benchHandles = ExerciseCard("ZZ92N8QsBdp6HCh3", "Bench Press", "CHEST", "BENCH")
    private val hammer = ExerciseCard("77f8d4e5-d97c-43ac-b4fc-d5ff35f67f8d", "Hammer Curl", "BICEPS", "HANDLES")
    private val punch = ExerciseCard("only-in-cable", "Alternating Crossover Punch", "CORE", "HANDLES")
    private val library = listOf(bench, benchHandles, hammer, punch)

    private val phoenixFile = """{"version":9,"exportedAt":"2026-12-28T08:00:00Z","appVersion":"1.0","privacy":{},"data":{
        "userProfiles":[{"id":"default","name":"Default","createdAt":1},{"id":"p2","name":"Emma","colorIndex":2,"createdAt":1},{"id":"empty","name":"Nobody","createdAt":1}],
        "workoutSessions":[
          {"id":"s1","timestamp":1000,"mode":"Old School","targetReps":8,"weightPerCableKg":40.5,"progressionKg":0.0,"duration":60000,"totalReps":27,"warmupReps":3,"workingReps":24,"isJustLift":false,"stopAtTop":false,"exerciseId":"Barbell_Bench_Press_-_Medium_Grip","exerciseName":"Barbell Bench Press - Medium Grip","routineSessionId":"g1","profileId":"p2","avgHeartRateBpm":120},
          {"id":"s2","timestamp":2000,"mode":"Echo Harder","targetReps":0,"weightPerCableKg":30.0,"progressionKg":0.0,"duration":5,"totalReps":9,"warmupReps":3,"workingReps":6,"isJustLift":false,"stopAtTop":false,"exerciseId":"Atlas_Stones","exerciseName":"Atlas Stones"}],
        "routines":[{"id":"r1","name":"Push","createdAt":5,"profileId":"p2"},{"id":"gone","name":"Old","createdAt":5,"deletedAt":6,"profileId":"p2"}],
        "routineExercises":[
          {"id":"e2","routineId":"r1","exerciseName":"Atlas Stones","exerciseId":"Atlas_Stones","orderIndex":0,"setReps":"5","weightPerCableKg":10.0},
          {"id":"e3","routineId":"r1","exerciseName":"Hammer Curls","exerciseId":"Hammer_Curls","orderIndex":2,"setReps":"AMRAP,AMRAP","weightPerCableKg":12.2,"mode":"TUTBeast"},
          {"id":"e1","routineId":"r1","exerciseName":"Bench","exerciseId":"Barbell_Bench_Press_-_Medium_Grip","orderIndex":1,"setReps":"10,8,6","weightPerCableKg":35.0,"mode":"OldSchool"}],
        "profileExerciseBaselines":[{"profileId":"p2","exerciseId":"Barbell_Bench_Press_-_Medium_Grip","oneRepMaxPerCableKg":52.5,"updatedAt":1,"revision":1}],
        "stockExerciseUserFields":[{"exerciseId":"Hammer_Curls","isFavorite":true}],
        "metricSamples":[]}}"""

    @Test
    fun readsAPhoenixBackup() {
        val file = assertNotNull(PhoenixData.decode(phoenixFile, library))
        assertEquals(listOf("default", "p2"), file.lifters.map { it.id })
        val s1 = file.workouts.first { it.id == "s1" }
        assertEquals(bench.id, s1.exerciseId)
        assertEquals(listOf(3, 24), listOf(s1.sets, s1.reps))
        assertEquals(40.5f, s1.topKgPerCable)
        assertEquals("g1", s1.groupId)
        assertEquals(120, s1.avgHeartRate)
        // Unknown there: the name stays, Echo has no fixed load, no profile means the default one.
        val s2 = file.workouts.first { it.id == "s2" }
        assertEquals(listOf("", "Atlas Stones", "Echo", "default"), listOf(s2.exerciseId, s2.exerciseName, s2.mode, s2.lifterId))
        assertNull(s2.topKgPerCable)

        val routine = file.routines.single()
        assertEquals(listOf(bench.id, hammer.id), routine.exerciseIds)
        assertEquals(setOf("Atlas Stones"), file.unknownExercises)
        assertEquals(ExerciseSettings(TrainingMode.OLD_SCHOOL, sets = 3, reps = 10, amrap = false), routine.perExercise[bench.id])
        assertEquals(true, routine.perExercise[hammer.id]?.amrap)
        assertEquals(TrainingMode.TUT_BEAST, routine.perExercise[hammer.id]?.mode)
        assertEquals(mapOf("p2" to mapOf(bench.id to 52.5f)), file.oneRepMaxes)
        assertEquals(setOf(hammer.id), file.favorites)

        val moved = PhoenixData.routinesFor(file, mapOf("p2" to "local"), emptyList()).single()
        assertEquals(mapOf("local::${bench.id}" to 35f, "local::${hammer.id}" to 12f), moved.overridesKg)
        assertEquals(listOf("s1"), PhoenixData.workoutsFor(file, mapOf("p2" to "local")).map { it.id })
    }

    @Test
    fun cableFilesAreNotTakenForPhoenix() {
        assertFalse(PhoenixData.isPhoenix(PersonalData.encode(emptyMap(), "web", "{}", 1L)))
        assertFalse(PhoenixData.isPhoenix("""{"version":2,"exportedAt":"x","appVersion":"1.3","data":{"workoutSessions":[],"profiles":[]}}"""))
        assertFalse(PhoenixData.isPhoenix("not json"))
        assertNull(PersonalData.decode("not json"))
    }

    private val niels = Lifter("a", "Niels", 0xFF2196F3.toInt())
    private val emma = Lifter("b", "Emma", 0xFFE91E63.toInt())
    private val workouts = listOf(
        HistoryEntry("w1", "a", "Bench Press ", 1000, "Eccentric", 3, 24, 40f, 1000, groupId = "g", exerciseId = benchHandles.id),
        HistoryEntry("w2", "a", punch.name, 2000, "Echo", 1, 12, null, 1000, groupId = "w2", exerciseId = punch.id)
    )
    private val routine = Routine(
        "r", "Push", listOf(bench.id, punch.id), percent = 70, sets = 3, reps = 10,
        overridesKg = mapOf("b::${bench.id}" to 22f), perExercise = mapOf(punch.id to ExerciseSettings(amrap = true, sets = 2))
    )

    private fun export(lifters: List<Lifter>) = PhoenixData.encode(
        lifters, workouts, listOf(routine), mapOf("a" to mapOf(bench.id to 60f, benchHandles.id to 50f, hammer.id to 25f, "05wiA4Eqtrj388Ui" to 20f, punch.id to 20f)),
        library, 90, 5000, "2026-12-28"
    ) { lifter, exercise, percent -> if (lifter == "a" && exercise == bench.id) 60f * percent / 100 else null }

    @Test
    fun exportComesBackTheSame() {
        val text = export(listOf(niels, emma))
        assertTrue(PhoenixData.isPhoenix(text))
        val file = assertNotNull(PhoenixData.decode(text, library))
        assertEquals(listOf("Niels" to niels.colorArgb, "Emma" to emma.colorArgb), file.lifters.map { it.name to it.color })
        assertEquals(listOf(3, 1), file.workouts.map { it.sets })
        assertEquals(listOf(24, 12), file.workouts.map { it.reps })
        assertEquals(listOf("Eccentric Only", "Echo"), file.workouts.map { it.mode })
        assertEquals(listOf("g", "w2"), file.workouts.map { it.groupId })
        // Everyone's own copy, with their own load.
        assertEquals(42f, file.routines[0].overridesKg["a::${bench.id}"])
        assertEquals(22f, file.routines[1].overridesKg["b::${bench.id}"])
        assertEquals(true, file.routines[0].perExercise[punch.id]?.amrap)
        // The rope and handles hammer curls are one there; the exercise it doesn't have is left out.
        assertEquals(mapOf("a" to mapOf(bench.id to 60f, benchHandles.id to 50f, hammer.id to 25f)), file.oneRepMaxes)
        // Back in Cable the original routine stays, with its % and progression.
        assertTrue(PhoenixData.routinesFor(file, mapOf("a" to "a", "b" to "b"), listOf(routine)).isEmpty())
    }

    @Test
    fun oneLifterBecomesTheDefaultProfile() {
        val file = assertNotNull(PhoenixData.decode(export(listOf(niels)), library))
        assertEquals(listOf("default"), file.lifters.map { it.id })
        assertEquals("r", file.routines.single().id)
    }
}
