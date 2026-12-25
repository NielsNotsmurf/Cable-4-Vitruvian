package nl.nielsnotsmurf.cleanui.sync

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.logic.Routine
import nl.nielsnotsmurf.cleanui.logic.Routines
import nl.nielsnotsmurf.cleanui.model.OneRepMax
import nl.nielsnotsmurf.cleanui.model.OneRepMaxSource

/** One thing on this device as a record: what to send, and when it was made if that's known. */
internal class LocalDoc(val data: JsonElement, val madeAt: Long? = null) {
    val hash: String = fnv(data.toString())

    private companion object {
        fun fnv(text: String): String {
            var h = -3750763034362895579L
            for (c in text) h = (h xor c.code.toLong()) * 1099511628211L
            return h.toULong().toString(36)
        }
    }
}

/**
 * Turns what's on this device into records and back: profiles, workouts, 1RMs and routines.
 * PINs, settings and heart rate sensors belong to a device and are never sent.
 */
internal class SyncData(
    private val store: CleanUiStore,
    private val gateway: TrainerGateway,
    private val newId: () -> String
) {
    suspend fun profiles(): List<SyncProfile> = gateway.syncSnapshot().profiles

    /** Every record on this device by key. Profiles without a cloud id get one in [ids]. */
    suspend fun read(ids: MutableMap<String, String>): Map<String, LocalDoc> {
        val host = gateway.syncSnapshot()
        // A device always has a profile. None means storage couldn't be read, not that everything was deleted.
        if (host.profiles.isEmpty()) throw SyncException("no_local_data")
        fun cloud(id: String) = ids.getOrPut(id) { newId() }
        val docs = LinkedHashMap<String, LocalDoc>()
        host.profiles.forEach { p ->
            docs["$PROFILE:${cloud(p.id)}"] = LocalDoc(buildJsonObject { put("name", p.name); put("color", p.colorArgb) })
        }
        host.workouts.forEach { w ->
            docs["$WORKOUT:${w.id}"] = LocalDoc(buildJsonObject {
                put("profile", cloud(w.lifterId))
                put("exercise", w.exerciseId)
                put("name", w.exerciseName)
                put("at", w.timestamp)
                put("mode", w.mode)
                put("sets", w.sets)
                put("reps", w.reps)
                w.topKg?.let { put("kg", it) }
                put("ms", w.durationMs)
                put("group", w.groupId)
                w.avgHeartRate?.let { put("hrAvg", it) }
                w.maxHeartRate?.let { put("hrMax", it) }
            }, w.timestamp)
        }
        store.storedOneRepMaxes.first().forEach { (lifter, list) ->
            list.forEach { (exercise, orm) ->
                docs["$ORM:${cloud(lifter)}$SEP$exercise"] = LocalDoc(buildJsonObject {
                    put("kg", orm.kg); put("source", orm.source.name); put("at", orm.updatedAt)
                }, orm.updatedAt)
            }
        }
        store.exerciseOneRepMaxes.first().forEach { (lifter, list) ->
            list.forEach { (exercise, kg) ->
                docs["$ORM_EXERCISE:${cloud(lifter)}$SEP$exercise"] = LocalDoc(buildJsonObject { put("kg", kg) })
            }
        }
        store.routines.first().forEach { r ->
            // Hand-set loads are kept per profile. Sorted, so the same routine always gives the same text.
            val loads = r.overridesKg.entries.map { (k, kg) -> k.remapped { cloud(it) } to kg }.sortedBy { it.first }.toMap()
            docs["$ROUTINE:${r.id}"] = LocalDoc(Json.parseToJsonElement(Routines.encode(listOf(r.copy(overridesKg = loads)))))
        }
        return docs
    }

    /** Stores records from the cloud here. Unreadable ones (from a newer version) are skipped. */
    suspend fun apply(records: List<SyncRecord>, ids: MutableMap<String, String>) {
        val local = ids.entries.associateTo(mutableMapOf()) { it.value to it.key }
        // A profile first seen here keeps its cloud id.
        fun here(cloud: String) = local.getOrPut(cloud) { ids[cloud] = cloud; cloud }

        val profiles = mutableListOf<SyncProfile>()
        val deletedProfiles = mutableListOf<String>()
        val workouts = mutableListOf<SyncWorkout>()
        val deletedWorkouts = mutableListOf<String>()
        val routines = mutableMapOf<String, Routine?>()
        records.forEach { r ->
            runCatching {
                val o = r.data as? JsonObject
                when (r.kind) {
                    PROFILE ->
                        if (o == null) deletedProfiles += here(r.id)
                        else profiles += SyncProfile(here(r.id), o.text("name")!!, o.getValue("color").jsonPrimitive.int)
                    WORKOUT ->
                        if (o == null) deletedWorkouts += r.id
                        else workouts += SyncWorkout(
                            id = r.id, lifterId = here(o.text("profile")!!), exerciseId = o.text("exercise").orEmpty(),
                            exerciseName = o.text("name").orEmpty(), timestamp = o.getValue("at").jsonPrimitive.long,
                            mode = o.text("mode").orEmpty(), sets = o.getValue("sets").jsonPrimitive.int,
                            reps = o.getValue("reps").jsonPrimitive.int, topKg = o["kg"]?.jsonPrimitive?.floatOrNull,
                            durationMs = o.getValue("ms").jsonPrimitive.long, groupId = o.text("group") ?: r.id,
                            avgHeartRate = o["hrAvg"]?.jsonPrimitive?.intOrNull, maxHeartRate = o["hrMax"]?.jsonPrimitive?.intOrNull
                        )
                    ORM -> {
                        val lifter = here(r.id.substringBefore(SEP))
                        val exercise = r.id.substringAfter(SEP)
                        if (o == null) store.clearOneRepMax(lifter, exercise)
                        else store.saveOneRepMax(lifter, exercise, OneRepMax(
                            o.getValue("kg").jsonPrimitive.float,
                            OneRepMaxSource.entries.firstOrNull { it.name == o.text("source") } ?: OneRepMaxSource.MANUAL,
                            o.getValue("at").jsonPrimitive.long
                        ))
                    }
                    ORM_EXERCISE -> store.saveExerciseOneRepMax(
                        here(r.id.substringBefore(SEP)), r.id.substringAfter(SEP), o?.getValue("kg")?.jsonPrimitive?.float
                    )
                    ROUTINE -> routines[r.id] = r.data?.let { d ->
                        val routine = Routines.decode(d.toString()).single()
                        routine.copy(overridesKg = routine.overridesKg.mapKeys { (k, _) -> k.remapped(::here) })
                    }
                }
            }
        }
        val changes = SyncChanges(profiles, deletedProfiles, workouts, deletedWorkouts)
        if (!changes.isEmpty) gateway.applySync(changes)
        if (routines.isNotEmpty()) store.editRoutines { now ->
            val byId = now.associateBy { it.id }
            now.mapNotNull { if (it.id in routines) routines[it.id] else it } +
                routines.values.filterNotNull().filter { it.id !in byId }
        }
    }

    private fun JsonObject.text(name: String): String? = this[name]?.jsonPrimitive?.contentOrNull

    /** "lifterId::exerciseId" with another lifter id. */
    private fun String.remapped(id: (String) -> String): String = id(substringBefore(SEP)) + SEP + substringAfter(SEP)

    companion object {
        const val PROFILE = "profile"
        const val WORKOUT = "workout"
        const val ORM = "orm"
        const val ORM_EXERCISE = "orm_ex"
        const val ROUTINE = "routine"
        private const val SEP = "::"
    }
}
