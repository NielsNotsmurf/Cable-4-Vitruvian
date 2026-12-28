package nl.nielsnotsmurf.cleanui.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import nl.nielsnotsmurf.cleanui.logic.ExerciseSettings
import nl.nielsnotsmurf.cleanui.logic.LoadCalculator
import nl.nielsnotsmurf.cleanui.logic.Routine
import nl.nielsnotsmurf.cleanui.logic.Routines
import nl.nielsnotsmurf.cleanui.model.EchoLevelChoice
import nl.nielsnotsmurf.cleanui.model.ExerciseCard
import nl.nielsnotsmurf.cleanui.model.HistoryEntry
import nl.nielsnotsmurf.cleanui.model.Lifter
import nl.nielsnotsmurf.cleanui.model.TrainingMode
import kotlin.math.roundToInt

/**
 * Reads and writes the backup file of the Project Phoenix app, so people can switch between the
 * two apps: profiles, workouts, routines, 1RMs and favourites. Only the file's field names are
 * shared with that app. Written against its backup version 9 (December 2026); when they change the
 * format, this is the only file to update.
 *
 * Both apps keep loads in kg per cable. Exercises have other ids there (free-exercise-db names),
 * see [PhoenixExercises].
 */
object PhoenixData {
    const val VERSION = 9
    private const val DEFAULT_PROFILE = "default"
    private const val AMRAP = "AMRAP"

    /** What a Phoenix file holds, already in Cable's models but still with the file's profile ids. */
    class File(
        val lifters: List<PersonalData.FileLifter>,
        val workouts: List<HistoryEntry>,
        val routines: List<Routine>,
        /** Profile id -> exercise id -> 1RM in kg per cable. */
        val oneRepMaxes: Map<String, Map<String, Float>>,
        val favorites: Set<String>,
        /** Exercises in its routines that Cable doesn't have; they are left out. */
        val unknownExercises: Set<String>
    )

    fun isPhoenix(text: String): Boolean = root(text) != null

    /** The file's root object, or null when it isn't a Phoenix backup. */
    private fun root(text: String): JsonObject? = runCatching {
        val root = Json.parseToJsonElement(text.trim().removePrefix("\uFEFF")) as? JsonObject ?: return null
        val data = root["data"] as? JsonObject ?: return null
        // Cable's own Android backup has the same outside, but calls its profiles "profiles".
        root.takeIf {
            "format" !in root && "version" in root && "profiles" !in data &&
                ("userProfiles" in data || "metricSamples" in data || "privacy" in root)
        }
    }.getOrNull()

    /** Null when [text] isn't a Phoenix backup. [exercises] is Cable's library. */
    fun decode(text: String, exercises: List<ExerciseCard>): File? {
        val data = root(text)?.get("data") as? JsonObject ?: return null
        val match = PhoenixExercises(exercises)
        val customNames = data.rows("customExercises").mapNotNull { o -> o.text("id")?.let { it to o.text("name") } }.toMap()
        fun exercise(o: JsonObject): ExerciseCard? {
            val id = o.text("exerciseId")
            return match.toCable(id, o.text("exerciseName") ?: customNames[id])
        }

        val workouts = data.rows("workoutSessions").mapNotNull { o ->
            val id = o.text("id") ?: return@mapNotNull null
            val time = o.long("timestamp") ?: return@mapNotNull null
            val working = o.int("workingReps") ?: 0
            val target = o.int("targetReps") ?: o.int("reps") ?: 0
            val mode = o.text("mode").orEmpty()
            val card = exercise(o)
            HistoryEntry(
                id = id,
                lifterId = o.text("profileId") ?: DEFAULT_PROFILE,
                exerciseName = card?.name ?: o.text("exerciseName") ?: if (o.bool("isJustLift") == true) "Just Lift" else "Workout",
                timestamp = time,
                mode = modeOf(mode)?.let(::sessionMode) ?: mode,
                sets = if (target > 0 && working > 0) (working / target).coerceAtLeast(1) else 1,
                reps = working.takeIf { it > 0 } ?: o.int("totalReps") ?: 0,
                topKgPerCable = o.float("weightPerCableKg").takeUnless { modeOf(mode) == TrainingMode.ECHO },
                durationMs = o.long("duration") ?: 0L,
                avgHeartRate = o.int("avgHeartRateBpm"),
                maxHeartRate = o.int("maxHeartRateBpm"),
                groupId = o.text("routineSessionId") ?: id,
                exerciseId = card?.id.orEmpty()
            )
        }

        val unknown = mutableSetOf<String>()
        val rows = data.rows("routineExercises").groupBy { it.text("routineId") }
        val routines = data.rows("routines").filter { it.long("deletedAt") == null }.mapNotNull { o ->
            val id = o.text("id") ?: return@mapNotNull null
            val found = rows[id].orEmpty().sortedBy { it.int("orderIndex") ?: 0 }.mapNotNull { row ->
                val card = exercise(row)
                if (card == null) row.text("exerciseName")?.let { unknown += it }
                card?.let { it.id to row }
            }.distinctBy { it.first }
            if (found.isEmpty()) return@mapNotNull null
            routine(id, o, found)
        }

        val oneRepMaxes = mutableMapOf<String, MutableMap<String, Float>>()
        data.rows("profileExerciseBaselines").forEach { o ->
            val kg = o.float("oneRepMaxPerCableKg")?.takeIf { it > 0f && it.isFinite() } ?: return@forEach
            val card = exercise(o) ?: return@forEach
            oneRepMaxes.getOrPut(o.text("profileId") ?: DEFAULT_PROFILE) { mutableMapOf() }[card.id] = kg
        }

        val favorites = (data.rows("stockExerciseUserFields").map { it to it.text("exerciseId") } +
            data.rows("customExercises").map { it to it.text("id") })
            .filter { (o, _) -> o.bool("isFavorite") == true }
            .mapNotNull { (_, id) -> match.toCable(id, customNames[id])?.id }.toSet()

        // Only profiles with something in them: Phoenix always writes its default profile too.
        val used = workouts.map { it.lifterId }.toSet() + routineOwners(data) + oneRepMaxes.keys
        val named = data.rows("userProfiles").mapNotNull { o ->
            val id = o.text("id") ?: return@mapNotNull null
            PersonalData.FileLifter(id, o.text("name")?.trim()?.ifEmpty { null } ?: "Phoenix", colorOf(o.int("colorIndex") ?: 0))
        }
        val lifters = named.filter { it.id in used } +
            (used - named.map { it.id }.toSet()).map { PersonalData.FileLifter(it, "Phoenix", colorOf(0)) }
        return File(lifters, workouts, routines, oneRepMaxes, favorites, unknown)
    }

    private fun routineOwners(data: JsonObject): Set<String> =
        data.rows("routines").filter { it.long("deletedAt") == null }.map { it.text("profileId") ?: DEFAULT_PROFILE }.toSet()

    /** Loads there are in kg, so they become hand-set loads here; reps and sets differ per exercise. */
    private fun routine(id: String, o: JsonObject, found: List<Pair<String, JsonObject>>): Routine {
        val owner = o.text("profileId") ?: DEFAULT_PROFILE
        val settings = found.associate { (exerciseId, row) ->
            val sets = row.text("setReps").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val mode = modeOf(row.text("mode").orEmpty()) ?: TrainingMode.OLD_SCHOOL
            exerciseId to ExerciseSettings(
                mode = mode,
                sets = sets.size.coerceIn(1, 10),
                reps = sets.firstNotNullOfOrNull { it.toIntOrNull() }?.coerceIn(1, 100) ?: 10,
                echoLevel = row.int("echoLevel")?.let { EchoLevelChoice.entries.getOrNull(it) }.takeIf { mode == TrainingMode.ECHO },
                eccentricPercent = row.int("eccentricLoad")?.coerceIn(0, 150).takeIf { mode == TrainingMode.ECHO },
                amrap = row.bool("isAMRAP") == true || (sets.isNotEmpty() && sets.all { it.toIntOrNull() == null })
            )
        }
        val first = settings.getValue(found.first().first)
        return Routine(
            id = id,
            name = o.text("name")?.trim()?.ifEmpty { null } ?: "Routine",
            exerciseIds = found.map { it.first },
            sets = first.sets!!,
            reps = first.reps!!,
            mode = first.mode!!,
            overridesKg = found.mapNotNull { (exerciseId, row) ->
                row.float("weightPerCableKg")?.takeIf { it > 0f && settings.getValue(exerciseId).mode != TrainingMode.ECHO }?.let {
                    "$owner::$exerciseId" to LoadCalculator.roundToStep(it).coerceIn(LoadCalculator.STEP_KG, LoadCalculator.MAX_KG)
                }
            }.toMap(),
            lastDoneAt = o.long("lastUsed"),
            perExercise = settings
        )
    }

    /** Puts the file's profiles on the ones here ([ids]: file id -> local id). */
    fun workoutsFor(file: File, ids: Map<String, String>): List<HistoryEntry> =
        file.workouts.mapNotNull { w -> ids[w.lifterId]?.let { w.copy(lifterId = it) } }

    /**
     * Routines to add: those [local] doesn't have yet. A routine that went to Phoenix and came back
     * is left as it is here, because Phoenix doesn't keep its % and progression.
     */
    fun routinesFor(file: File, ids: Map<String, String>, local: List<Routine>): List<Routine> =
        file.routines
            .filter { r -> local.none { r.id == it.id || r.id.startsWith("${it.id}$PER_LIFTER") } }
            .map { r ->
                r.copy(overridesKg = r.overridesKg.mapKeys { (key, _) ->
                    val from = key.substringBefore("::")
                    "${ids[from] ?: from}::${key.substringAfter("::")}"
                })
            }

    /** Between a routine's id and the lifter's, when each lifter gets an own copy. */
    private const val PER_LIFTER = "~"

    /**
     * A backup file Phoenix can restore. Routines there belong to one profile and hold loads in kg,
     * so every lifter gets a copy with [loadKg] (lifter id, exercise id, % of 1RM) filled in.
     */
    fun encode(
        lifters: List<Lifter>,
        workouts: List<HistoryEntry>,
        routines: List<Routine>,
        oneRepMaxes: Map<String, Map<String, Float>>,
        exercises: List<ExerciseCard>,
        restSeconds: Int,
        now: Long,
        /** ISO date, "2026-12-28". */
        today: String,
        loadKg: (lifterId: String, exerciseId: String, percent: Int) -> Float?
    ): String {
        val match = PhoenixExercises(exercises)
        val cards = exercises.associateBy { it.id }
        // One lifter here is the default profile there, so nobody ends up with an extra empty profile.
        fun profile(id: String) = if (lifters.size == 1) DEFAULT_PROFILE else id
        val known = lifters.map { it.id }.toSet()
        val history = workouts.filter { it.lifterId in known }

        val data = buildJsonObject {
            put("userProfiles", array(lifters.mapIndexed { i, l ->
                buildJsonObject {
                    put("id", profile(l.id))
                    put("name", l.name)
                    put("colorIndex", COLORS.indexOf(l.colorArgb).takeIf { it >= 0 } ?: (i % COLORS.size))
                    put("createdAt", history.filter { it.lifterId == l.id }.minOfOrNull { it.timestamp } ?: now)
                }
            }))
            put("workoutSessions", array(history.map { w ->
                val sets = w.sets.coerceAtLeast(1)
                buildJsonObject {
                    put("id", w.id)
                    put("timestamp", w.timestamp)
                    put("mode", modeOf(w.mode)?.let(::sessionMode) ?: w.mode)
                    put("targetReps", (w.reps / sets).coerceAtLeast(0))
                    put("weightPerCableKg", w.topKgPerCable ?: 0f)
                    put("progressionKg", 0f)
                    put("duration", w.durationMs)
                    put("totalReps", w.reps)
                    put("warmupReps", 0)
                    put("workingReps", w.reps)
                    put("isJustLift", w.exerciseName == "Just Lift")
                    put("stopAtTop", false)
                    if (w.exerciseId.isNotEmpty()) put("exerciseId", match.toPhoenix(w.exerciseId))
                    put("exerciseName", w.exerciseName.trim())
                    if (w.groupId != w.id) put("routineSessionId", w.groupId)
                    put("profileId", profile(w.lifterId))
                    w.avgHeartRate?.let { put("avgHeartRateBpm", it) }
                    w.maxHeartRate?.let { put("maxHeartRateBpm", it) }
                }
            }))

            val copies = routines.flatMap { r ->
                lifters.map { l -> Triple(if (lifters.size == 1) r.id else "${r.id}$PER_LIFTER${l.id}", r, l) }
            }
            put("routines", array(copies.map { (id, r, l) ->
                buildJsonObject {
                    put("id", id)
                    put("name", r.name.trim().ifEmpty { "Routine" })
                    put("createdAt", r.lastRaisedAt.takeIf { it > 0 } ?: now)
                    r.lastDoneAt?.let { put("lastUsed", it) }
                    put("profileId", profile(l.id))
                }
            }))
            put("routineExercises", array(copies.flatMap { (id, r, l) ->
                r.exerciseIds.mapNotNull { cards[it] }.mapIndexed { i, card -> routineExercise(id, i, r, l.id, card, match, restSeconds, loadKg) }
            }))

            // Two Cable exercises (bar and handles) can be one there: the heaviest 1RM counts.
            // Exercises without a counterpart are left out, Phoenix would report them as errors.
            put("profileExerciseBaselines", array(oneRepMaxes.filterKeys { it in known }.flatMap { (lifterId, all) ->
                all.entries.mapNotNull { (id, kg) -> match.slugOf(id)?.let { it to kg } }
                    .groupBy({ it.first }, { it.second })
                    .map { (slug, kgs) ->
                        buildJsonObject {
                            put("profileId", profile(lifterId))
                            put("exerciseId", slug)
                            put("oneRepMaxPerCableKg", kgs.max())
                            put("updatedAt", now)
                            put("revision", 1)
                        }
                    }
            }))
            put("stockExerciseUserFields", array(exercises.filter { it.isFavorite }.mapNotNull { match.slugOf(it.id) }.distinct().map { slug ->
                buildJsonObject {
                    put("exerciseId", slug)
                    put("isFavorite", true)
                }
            }))
        }
        return buildJsonObject {
            put("version", VERSION)
            put("exportedAt", "${today}T00:00:00Z")
            put("appVersion", "Cable")
            put("data", data)
        }.toString()
    }

    private fun routineExercise(
        routineId: String, index: Int, r: Routine, lifterId: String, card: ExerciseCard,
        match: PhoenixExercises, restSeconds: Int, loadKg: (String, String, Int) -> Float?
    ): JsonObject {
        val own = r.perExercise[card.id]
        val mode = Routines.modeFor(r.mode, r.perExercise, card.id)
        val sets = Routines.setsFor(r.sets, r.perExercise, card.id).coerceAtLeast(1)
        val reps = Routines.repsFor(r.reps, r.perExercise, card.id)
        val amrap = Routines.amrapFor(r.amrap, r.perExercise, card.id)
        val cable = if (card.cableConfig == "SINGLE") "SINGLE" else "DOUBLE"
        return buildJsonObject {
            put("id", "$routineId#$index")
            put("routineId", routineId)
            put("exerciseName", card.name.trim())
            put("exerciseMuscleGroup", card.muscleGroup.ifBlank { "Full Body" })
            put("exerciseEquipment", "")
            put("exerciseDefaultCableConfig", cable)
            put("exerciseId", match.toPhoenix(card.id))
            put("cableConfig", cable)
            put("orderIndex", index)
            put("setReps", List(sets) { if (amrap) AMRAP else reps.toString() }.joinToString(","))
            put("weightPerCableKg", if (card.isBodyweight) 0f else r.overridesKg["$lifterId::${card.id}"] ?: loadKg(lifterId, card.id, r.percent) ?: START_KG)
            put("mode", when (mode) {
                TrainingMode.OLD_SCHOOL -> "OldSchool"
                TrainingMode.PUMP -> "Pump"
                TrainingMode.TUT -> "TUT"
                TrainingMode.TUT_BEAST -> "TUTBeast"
                TrainingMode.ECCENTRIC_ONLY -> "EccentricOnly"
                TrainingMode.ECHO -> "Echo"
            })
            put("eccentricLoad", own?.eccentricPercent ?: 100)
            put("echoLevel", (own?.echoLevel ?: EchoLevelChoice.HARDER).ordinal)
            put("restSeconds", restSeconds)
            put("setRestSeconds", List(sets) { restSeconds }.toString())
            put("isAMRAP", amrap)
            put("isBodyweight", card.isBodyweight)
        }
    }

    /** A light load for an exercise nobody has a 1RM for. */
    private const val START_KG = 5f

    /** "Old School", "OldSchool" and "Program:OldSchool" are all in use; Echo can carry its level. */
    private fun modeOf(text: String): TrainingMode? {
        val t = text.substringAfter("Program:").lowercase().filter { it.isLetter() }
        return when {
            t == "oldschool" -> TrainingMode.OLD_SCHOOL
            t == "pump" -> TrainingMode.PUMP
            t == "tut" -> TrainingMode.TUT
            t == "tutbeast" -> TrainingMode.TUT_BEAST
            t.startsWith("eccentric") -> TrainingMode.ECCENTRIC_ONLY
            t.startsWith("echo") -> TrainingMode.ECHO
            else -> null
        }
    }

    private fun sessionMode(mode: TrainingMode): String =
        if (mode == TrainingMode.ECCENTRIC_ONLY) "Eccentric Only" else mode.label

    /** Same colours as the profile screen offers. */
    private val COLORS = listOf(0xFF6200EE, 0xFF2196F3, 0xFF4CAF50, 0xFFFF9800, 0xFFF44336, 0xFF009688, 0xFFE91E63, 0xFFFF5722).map { it.toInt() }

    private fun colorOf(index: Int): Int = COLORS[index.mod(COLORS.size)]

    private fun array(rows: List<JsonElement>) = JsonArray(rows)

    private fun JsonObject.rows(key: String): List<JsonObject> = (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
    private fun JsonObject.value(key: String) = this[key] as? JsonPrimitive
    private fun JsonObject.text(key: String) = value(key)?.contentOrNull
    private fun JsonObject.int(key: String) = value(key)?.let { it.intOrNull ?: it.floatOrNull?.roundToInt() }
    private fun JsonObject.long(key: String) = value(key)?.longOrNull
    private fun JsonObject.float(key: String) = value(key)?.floatOrNull
    private fun JsonObject.bool(key: String) = value(key)?.booleanOrNull
}

/**
 * Pairs Cable's exercises with the free-exercise-db ones Phoenix uses. The common lifts are listed
 * by hand; the rest pairs up when the names are the same ("Hammer Curl" and "Hammer Curls").
 */
class PhoenixExercises(private val exercises: List<ExerciseCard>) {
    private val byId = exercises.associateBy { it.id }
    private val byName = exercises.sortedByDescending { it.popularity }.groupBy { key(it.name) }

    /** The Cable exercise for a Phoenix id and name; null when there's none. Older Phoenix files use Cable's own ids. */
    fun toCable(id: String?, name: String?): ExerciseCard? {
        byId[id]?.let { return it }
        PAIRS[id]?.firstNotNullOfOrNull { byId[it] }?.let { return it }
        return byName[key(name ?: id?.takeIf { '_' in it } ?: return null)]?.firstOrNull()
    }

    /** The Phoenix id of a Cable exercise, or null when nothing there is the same. */
    fun slugOf(id: String): String? = SLUGS[id]

    /** Like [slugOf], but falls back to Cable's id: Phoenix then goes by the exercise's name. */
    fun toPhoenix(id: String): String = SLUGS[id] ?: id

    companion object {
        private val NOT_WORD = Regex("[^a-z0-9]+")

        private fun key(name: String): String =
            name.lowercase().split(NOT_WORD).filter { it.isNotEmpty() }.map { it.trimEnd('s') }.sorted().joinToString(" ")

        /** Phoenix id -> Cable ids; an import takes the first one the library has. */
        private val PAIRS: Map<String, List<String>> = mapOf(
            "Barbell_Bench_Press_-_Medium_Grip" to listOf("b5d0f3d1-994b-4589-9d2b-b3f36f1412c7"),
            "Dumbbell_Bench_Press" to listOf("ZZ92N8QsBdp6HCh3"),
            "Barbell_Incline_Bench_Press_-_Medium_Grip" to listOf("IRJrP1HLEvLeAYwt", "8a1690db-cb4f-4e0a-9f66-425e0d5fc3c3"),
            "Incline_Dumbbell_Press" to listOf("aR4mXWcgsqNaxw4C", "99dda2a6-96fa-4d82-970d-58b69425d4db"),
            "Decline_Barbell_Bench_Press" to listOf("86CrkMrBHgaM0F37"),
            "Decline_Dumbbell_Bench_Press" to listOf("Hgy56KiC5KIkfnKa"),
            "Close-Grip_Barbell_Bench_Press" to listOf("63dc79af-81cd-4180-afea-e07204d2b0fd"),
            "Dumbbell_Floor_Press" to listOf("NGccEsSujysaQIed"),
            "Dumbbell_Flyes" to listOf("d476fb75-69c2-44c9-8cb5-f477572a20c4", "022e4412-1a63-4b75-8685-11f8a1136f56"),
            "Incline_Dumbbell_Flyes" to listOf("nLSiGdO5Pt5xB2Jl"),
            "Cable_Crossover" to listOf("b3ba4645-6b3f-4058-b1f4-0d8fc3e49dff"),
            "Barbell_Squat" to listOf("edf191ba-df39-45a3-b2b2-d14c266fc805", "lpnNPw86Vud67vWQ", "UjIGHxCav-lS9B2I", "MUqWc_cySh8Szk49"),
            "Front_Barbell_Squat" to listOf("b254f76e-3109-4db3-bae7-63ea400e63f1", "rwTxzKiYAl8UENGp", "c6a055b1-453e-42fa-8e1e-2c7b7337c2a8"),
            "Goblet_Squat" to listOf("wmNz4Hk9A8_ls07m", "8c291e21-6e26-49ff-9e24-048d6868f05d", "7g8m11dxjxFtlVaE"),
            "Zercher_Squats" to listOf("bGY-qHuQ4SSqd2lB"),
            "Overhead_Squat" to listOf("iXyCCE5OzEeOL72t"),
            "Barbell_Deadlift" to listOf("e64c7837-52e2-4b97-b771-cf08ab861af1"),
            "Romanian_Deadlift" to listOf("1c4f037a-1cab-4133-b72a-458be3e7018d", "49c4594c-f997-4d70-8008-b293e247e2e4", "rMYzHKGP3u9agdih", "WAB_Z7EUGeUxF9ce"),
            "Sumo_Deadlift" to listOf("c555d400-cd2d-4439-af8d-d98140fef664"),
            "Stiff-Legged_Barbell_Deadlift" to listOf("NmYpPDrf9XstKbEH"),
            "Rack_Pulls" to listOf("Pa7L7GPGmD7zSNOr"),
            "Trap_Bar_Deadlift" to listOf("gGIzIbB5DSuzyKd5"),
            "Good_Morning" to listOf("466aeaab-97f1-4a25-804e-67a87a9e5e75", "HFrc4ELZxjSKX8PW", "enuJ_FgAzXDLAweK"),
            "Pull_Through" to listOf("LoaPkKfJhQSfn-vH", "9eb0aa7a-f91b-415c-ac95-1f3e66e2bb79"),
            "Bent_Over_Barbell_Row" to listOf("67195cbd-7e2b-4d96-804b-0182b8bf2bab", "cJt26IdtckFcJsq1", "rC0baJJTFuQdbwng"),
            "Bent_Over_Two-Dumbbell_Row" to listOf("31ea9d9e-669c-4752-9f44-80c3fa864021"),
            "Reverse_Grip_Bent-Over_Rows" to listOf("cc7f2c3a-20bd-4a3e-8d5a-393420386c23", "aea28a4b-d442-4bba-8c64-1e1780d243dd", "BRd2HV_4zo1M5V1e"),
            "Seated_Cable_Rows" to listOf("tn8HJeXMdU_8IDT_", "lqezCotrgYPfpuDg", "dn1p_QdQgEyMS1y8", "6lVw6FkK5vYW8lGl", "RlsTRSKnxy-NQ8DY", "UHoVboL0UG5PobzU", "6cpDDeMzOKRsKKYv"),
            "Barbell_Rear_Delt_Row" to listOf("L1rpJxWOVkooOilR"),
            "Alternating_Renegade_Row" to listOf("Qkm5D3V0z13e7LGT", "abb1ce56-759d-4cd9-af94-c14c0d7537c7"),
            "Barbell_Shoulder_Press" to listOf("68c3b06f-1767-44fd-9676-e1a4d1c7699b"),
            "Dumbbell_Shoulder_Press" to listOf("0040d53f-85c7-4564-b14e-9b38c979b461"),
            "Seated_Dumbbell_Press" to listOf("DAMowL4fXivfWnFF", "9ekHzCsiV_EbzS0Q", "oFlrSYKQ2ZpmyP69"),
            "Arnold_Dumbbell_Press" to listOf("3cd0a0cb-8e56-4b0e-83a0-d88ff369749f"),
            "Side_Lateral_Raise" to listOf("rIjnJFQUK3mDbwBW", "qfeYOQWqoOIAw_0H", "8WHxwWifeoVP8vLq", "Y030qNm3LisddglM"),
            "Front_Dumbbell_Raise" to listOf("d38c603f-42a4-4317-8ab9-9a226f41dac7", "DL9vy76nqDUN-C39"),
            "Front_Cable_Raise" to listOf("YZ82MoaAeOm4rVTL", "d40ae794-5202-4909-a753-77917bd914d3", "XNfzZZ_CO6H06iPp"),
            "Cable_Rear_Delt_Fly" to listOf("20b9cd61-8720-4546-a3c0-8926e3b37559"),
            "Reverse_Flyes" to listOf("0zZA4M7uhQ9zi-qi", "w7GvCyjz7FQ_18iw"),
            "Upright_Barbell_Row" to listOf("7d141cfb-fdde-4320-8553-1e03f6b4e9bd", "dolYIaKI1o1wn_Oh"),
            "Standing_Dumbbell_Upright_Row" to listOf("513b8b5b-5315-4510-87c6-04df95a51053"),
            "Upright_Cable_Row" to listOf("6Q9E-cUbwO7mhAbG"),
            "Face_Pull" to listOf("lKxWrGuEzVcxLYqG", "CZp8oeIT32m1oO8o"),
            "Barbell_Shrug" to listOf("1cAPp9FYOqgEFDfm"),
            "Dumbbell_Shrug" to listOf("e1e6eda5-42e7-45ee-82e6-ce97746ae0ca"),
            "Barbell_Curl" to listOf("b2fb6fcd-3f47-403d-bad1-0f5e3f62d048", "k-PGXPztgc5uS42S"),
            "Dumbbell_Bicep_Curl" to listOf("fc5ca114-3cb6-462a-ab54-7ef1233b5fc2"),
            "Seated_Dumbbell_Curl" to listOf("I4ZzPJg0qt7dw8sV", "xfANU256X8tv1hUU"),
            "Reverse_Barbell_Curl" to listOf("lird71_6aqwu88tw", "X9EUD_qwbhc2EIQw"),
            "Standing_Dumbbell_Reverse_Curl" to listOf("NFtfHV_LdJnwXJO8"),
            "Hammer_Curls" to listOf("05wiA4Eqtrj388Ui", "77f8d4e5-d97c-43ac-b4fc-d5ff35f67f8d"),
            "Preacher_Curl" to listOf("4ksnpJ1IfVp7QH5n"),
            "Concentration_Curls" to listOf("wgiwmR1yt3QJtiWs", "nFR6tLChZbdWvLhP"),
            "Standing_Overhead_Barbell_Triceps_Extension" to listOf("_i1E704BS8bngWrv", "L3m5K_4X7ztA2yXV", "qzYXOq7xVNS-9gcT"),
            "Triceps_Overhead_Extension_with_Rope" to listOf("RASpI84AvAi3ucvr"),
            "Standing_Dumbbell_Triceps_Extension" to listOf("bf1437e9-f8ca-4bfe-b766-af5fee1834a5", "e3c59976-efa7-4e7d-8848-77e864ba1d0f"),
            "EZ-Bar_Skullcrusher" to listOf("cOaTQ1ljsuUom_cn", "d99a9738-3828-42a6-815e-459c1f825ff9", "vI7FQn2KAPJxBS-n", "6hCTlg47HzDa8KMH"),
            "Lying_Dumbbell_Tricep_Extension" to listOf("NTtSMyHmJmTE7iQ5", "a1f4e3d7-8ab4-442d-ba06-8dfd9c11e248"),
            "Tricep_Dumbbell_Kickback" to listOf("IrPf7PCbwEcuJEG5", "fs5XmqhpN9Mk9mnF", "85c0aa8d-d0e4-4ba0-a802-a557affd1116"),
            "Barbell_Hip_Thrust" to listOf("39689096-7fb9-46aa-a411-59c5c6886c5d", "T6Vf4-OIurKVfECK", "o6m-8Vt7VBtb0zNj"),
            "Barbell_Glute_Bridge" to listOf("6fQ73rEu3CXnMdY6", "Nt9h8E_VjwMXl0CP", "eh2ElKDA1-0NYgK1", "RZtNggNHiRbBJyO2"),
            "Glute_Kickback" to listOf("e280829c-aa17-4812-b8fa-bcd0d89ad815", "PfDaDszTwYX2Kh0O"),
            "Leg_Extensions" to listOf("VdQc5XkuKLuauqhn", "128a2325-bee2-46e5-9124-1d2f2f44f44c", "IIglddaLiD3aFW9a", "Xcaj16Dwf3CFZp7G", "K-YedLFEl0jIZ0Oy", "yEp_qL0Rdlu8lURJ"),
            "Lying_Leg_Curls" to listOf("xh7phUUawthAuF41", "cJkTi7rZz0DmvcIF"),
            "Standing_Leg_Curl" to listOf("2G-D8vn2pvW5wVMi"),
            "Standing_Calf_Raises" to listOf("287a9e39-fd0f-426f-bac1-2b121befb397", "j3Y1MpvaeGPy0o99", "SfPmFe9Tm9CVQ9hC", "e74RvoLRZs5arglE", "957be087-320a-4e24-ac49-daef883cc6f9", "VY_wFggrTF1Mg-PR"),
            "Seated_Calf_Raise" to listOf("4e437374-5b96-4e9f-bf20-5ad275266fb6", "uswNmWgAK9AdRXja"),
            "Dumbbell_Side_Bend" to listOf("fac6aba0-44a3-4a97-8db4-7ec08c1d942b"),
            "Pallof_Press" to listOf("1dcc023d-b326-4b48-bd31-b3cdebba3ac8"),
            "Pushups" to listOf("COPwrFLlJNQGK1x_", "060MtnqsajfwLfCG"),
            "Decline_Push-Up" to listOf("v0NgxXnrmmuzAfnY"),
            "Plank" to listOf("U9nn8f-vcAltrR-E"),
            "Mountain_Climbers" to listOf("2S9GLUWvISCI0RFC"),
            "Sit-Up" to listOf("iAlBEVYGhzdWuyC8"),
            "Reverse_Crunch" to listOf("qbcMU1eW8y3PBRxk"),
            "Russian_Twist" to listOf("lgYX50v_dhlQzGkS"),
            "Superman" to listOf("JH1eQMPX24Aggl6o", "_lhY8AZnh7IYX_l_"),
            "Kneeling_Squat" to listOf("g8ORRFXiKwPYJSuk"),
            "Inchworm" to listOf("Sn57z0sEiQCQpgfJ")
        )

        private val SLUGS: Map<String, String> = PAIRS.entries.flatMap { (slug, ids) -> ids.map { it to slug } }.toMap()
    }
}
