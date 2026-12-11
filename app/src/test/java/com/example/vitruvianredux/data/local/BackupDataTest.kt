package com.example.vitruvianredux.data.local

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The backup file keeps every field, stays readable for older files, and keeps loads on the right exercise ids. */
class BackupDataTest {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    private val routine = RoutineExerciseEntity(
        id = "re1", routineId = "r1", exerciseName = "Bench", exerciseMuscleGroup = "Chest",
        exerciseEquipment = "BAR", exerciseDefaultCableConfig = "DOUBLE", exerciseId = "ex-bench",
        cableConfig = "DOUBLE", orderIndex = 0, setReps = "[10,8]", weightPerCableKg = 22.5f,
        setWeights = "[22.5,25.0]", mode = "Pump", eccentricLoad = 120, echoLevel = 2, progressionKg = 1.5f,
        restSeconds = 90, duration = 30, setRestSeconds = "[60,90]", perSetRestTime = true, isAMRAP = true
    )

    @Test
    fun routineExerciseSurvivesBackupRoundTrip() {
        assertEquals(routine, routine.toBackup().toEntity())
    }

    @Test
    fun personalRecordKeepsItsExerciseIdAndProfile() {
        val pr = PersonalRecordEntity(
            id = 7, profileId = "anna", exerciseId = "ex-squat", weightPerCableKg = 40f, reps = 5,
            timestamp = 99L, workoutMode = "OldSchool", prType = "MAX_VOLUME", volume = 200f
        )
        assertEquals(pr, pr.toBackup().toEntity())
    }

    @Test
    fun fullBackupJsonRoundTripKeepsAllContent() {
        val content = BackupContent(
            routines = listOf(RoutineBackup("r1", "Push", createdAt = 1L)),
            routineExercises = listOf(routine.toBackup()),
            personalRecords = listOf(PersonalRecordBackup(1, "anna", "ex-squat", 40f, 5, 99L, "OldSchool")),
            appPreferences = AppPreferencesBackup("LB", false, true, false, false, 12),
            exerciseDefaults = listOf(ExerciseDefaultsBackup("anna", "{\"a\":1}", "{\"ex-bench_DOUBLE\":{}}")),
            favoriteExerciseIds = listOf("ex-bench", "ex-squat")
        )
        val backup = BackupData(exportedAt = "t", appVersion = "1", data = content)
        assertEquals(backup, json.decodeFromString<BackupData>(json.encodeToString(backup)))
    }

    @Test
    fun olderBackupWithoutFavoritesStillLoads() {
        val old = """{"version":2,"exportedAt":"t","appVersion":"1.3","futureField":1,"data":{"routines":[],"somethingNew":[]}}"""
        val parsed = json.decodeFromString<BackupData>(old)
        assertEquals(emptyList<String>(), parsed.data.favoriteExerciseIds)
        assertNull(parsed.data.appPreferences)
    }

    @Test
    fun exerciseDefaultsMergeKeepsLocalAndLetsFileWin() {
        val merged = mergeExerciseDefaultMaps("""{"ex1_DOUBLE":{"w":1},"ex2_DOUBLE":{"w":2}}""", """{"ex2_DOUBLE":{"w":9},"ex3_SINGLE":{"w":3}}""")!!
        val obj = Json.parseToJsonElement(merged).jsonObject
        assertEquals(setOf("ex1_DOUBLE", "ex2_DOUBLE", "ex3_SINGLE"), obj.keys)
        assertEquals("""{"w":9}""", obj["ex2_DOUBLE"].toString())
        assertEquals("""{"w":1}""", mergeExerciseDefaultMaps("""{"w":1}""", null))
    }
}
