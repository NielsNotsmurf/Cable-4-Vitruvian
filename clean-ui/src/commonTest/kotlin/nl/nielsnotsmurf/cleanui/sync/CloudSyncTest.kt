package nl.nielsnotsmurf.cleanui.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.data.KeyValueStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.logic.Routine
import nl.nielsnotsmurf.cleanui.model.CleanSettings
import nl.nielsnotsmurf.cleanui.model.ExerciseCard
import nl.nielsnotsmurf.cleanui.model.ExerciseGuide
import nl.nielsnotsmurf.cleanui.model.HistoryEntry
import nl.nielsnotsmurf.cleanui.model.LastPlan
import nl.nielsnotsmurf.cleanui.model.LedScheme
import nl.nielsnotsmurf.cleanui.model.LiftRecord
import nl.nielsnotsmurf.cleanui.model.Lifter
import nl.nielsnotsmurf.cleanui.model.OneRepMax
import nl.nielsnotsmurf.cleanui.model.OneRepMaxSource
import nl.nielsnotsmurf.cleanui.model.SetPlan
import nl.nielsnotsmurf.cleanui.model.TestAnchor
import nl.nielsnotsmurf.cleanui.model.TrainerConnection
import nl.nielsnotsmurf.cleanui.model.WeightUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val BENCH = "bench"
private const val SQUAT = "squat"

/** Behaves like sync-backend: last write wins, every write gets a new sequence number. */
private class FakeServer : HttpSender {
    class Row(val kind: String, val id: String, val data: String?, val at: Long, val seq: Long)

    val rows = linkedMapOf<String, Row>()
    var user = "u1"
    var online = true
    var pushes = 0
    private var seq = 0L

    override suspend fun send(method: String, url: String, token: String?, body: String?): HttpReply {
        if (!online) error("no network")
        val path = url.removePrefix(SyncApi.SYNC_URL)
        return when {
            path == "/auth/verify" -> HttpReply(200, """{"token":"t-$user","user":"$user"}""")
            path == "/auth/logout" -> HttpReply(200, "{}")
            token != "t-$user" -> HttpReply(401, """{"error":"unauthorized"}""")
            path == "/account" -> { rows.clear(); user = "u2"; HttpReply(200, "{}") }
            path == "/sync/push" -> {
                pushes++
                Json.parseToJsonElement(body!!).jsonObject.getValue("records").jsonArray.map { it.jsonObject }.forEach { r ->
                    val kind = r.getValue("kind").jsonPrimitive.content
                    val id = r.getValue("id").jsonPrimitive.content
                    val at = r.getValue("updatedAt").jsonPrimitive.long
                    val key = "$kind:$id"
                    if (rows[key]?.let { it.at >= at } == true) return@forEach
                    rows[key] = Row(kind, id, r.getValue("data").toString().takeUnless { r.getValue("deleted").jsonPrimitive.boolean }, at, ++seq)
                }
                HttpReply(200, "{}")
            }
            else -> {
                val since = path.substringAfter("since=").toLong()
                val page = rows.values.filter { it.seq > since }.sortedBy { it.seq }.take(3) // small pages on purpose
                HttpReply(200, buildJsonObject {
                    putJsonArray("records") {
                        page.forEach { r ->
                            addJsonObject {
                                put("kind", r.kind); put("id", r.id); put("data", r.data?.let(::JsonPrimitive) ?: JsonNull)
                                put("updated_at", r.at); put("deleted", if (r.data == null) 1 else 0); put("seq", r.seq)
                            }
                        }
                    }
                    put("cursor", page.lastOrNull()?.seq ?: since)
                }.toString())
            }
        }
    }
}

private class FakeGateway(vararg names: Pair<String, String>) : TrainerGateway {
    var profiles = names.map { SyncProfile(it.first, it.second, 1) }
    var workouts = listOf<SyncWorkout>()
    /** The Android app keeps its own row for a workout it already has. */
    var lossy = false

    override suspend fun syncSnapshot() = SyncSnapshot(profiles, workouts)
    override suspend fun applySync(changes: SyncChanges) {
        profiles = (profiles.map { p -> changes.profiles.firstOrNull { it.id == p.id } ?: p } +
            changes.profiles.filter { c -> profiles.none { it.id == c.id } })
            .let { all -> all.filter { it.id !in changes.deletedProfiles }.ifEmpty { all.take(1) } }
        workouts = workouts.filter { it.id !in changes.deletedWorkouts && changes.workouts.none { w -> w.id == it.id } } +
            changes.workouts.map { if (lossy) it.copy(sets = 1, mode = "?") else it }
    }

    override val lifters: Flow<List<Lifter>> get() = flowOf(profiles.map { Lifter(it.id, it.name, it.colorArgb) })
    override val activeLifterIds: Flow<List<String>> = flowOf(emptyList())
    override fun setActiveLifters(lifterIds: List<String>) {}
    override fun addLifter(name: String, colorArgb: Int) {}
    override fun deleteLifter(lifterId: String) {}
    override val connection: Flow<TrainerConnection> = flowOf(TrainerConnection.Disconnected)
    override val weightUnit: Flow<WeightUnit> = flowOf(WeightUnit.KG)
    override val exercises: Flow<List<ExerciseCard>> = flowOf(emptyList())
    override val bestSetsByLifter: Flow<Map<String, List<LiftRecord>>> = flowOf(emptyMap())
    override suspend fun relatedOneRepMaxKg(lifterId: String, exercise: ExerciseCard): Float? = null
    override val defaultReps = 10
    override suspend fun lastPlan(lifterId: String, exercise: ExerciseCard): LastPlan? = null
    override suspend fun toggleFavorite(exerciseId: String) {}
    override suspend fun lastUsedLoadKg(lifterId: String, exercise: ExerciseCard): Float? = null
    override fun startExercise(plan: SetPlan, onStarted: () -> Unit, onFailed: (String) -> Unit) {}
    override val oneRepMaxTestExercises: List<TestAnchor> = emptyList()
    override suspend fun exerciseGuide(exerciseId: String): ExerciseGuide? = null
    override fun startSingleAttempt(lifterId: String, exercise: ExerciseCard, kg: Float, onStarted: () -> Unit, onFailed: (String) -> Unit) {}
    override val history: Flow<List<HistoryEntry>> = flowOf(emptyList())
    override fun deleteWorkouts(ids: List<String>) {}
    override val settings: Flow<CleanSettings> = flowOf(CleanSettings())
    override fun updateSettings(transform: (CleanSettings) -> CleanSettings) {}
    override val ledSchemes: List<LedScheme> = emptyList()
    override fun setLedScheme(index: Int) {}
    override fun switchToClassicUi() {}
}

private var clock = 1_000_000L

private class Device(server: FakeServer, vararg profiles: Pair<String, String>, val offset: Long = 0L) {
    private val kv = object : KeyValueStore {
        val state = MutableStateFlow<Map<String, Any>>(emptyMap())
        override val data: Flow<Map<String, Any>> = state.map { it }
        override suspend fun edit(block: (MutableMap<String, Any>) -> Unit) { state.value = state.value.toMutableMap().also(block) }
    }
    val store = CleanUiStore(kv) { null }
    val gateway = FakeGateway(*profiles)
    var saved: String? = null
    val sync = CloudSync(store, gateway, object : SyncStorage {
        override suspend fun read() = saved
        override suspend fun write(text: String?) { saved = text }
    }, server, now = { ++clock + offset })

    suspend fun signIn() { assertNull(sync.signIn("Me@X.nl", "123456")); round() }
    suspend fun round() { sync.round(); assertNull(sync.status.value.problem) }
    suspend fun orm(lifter: String, exercise: String) = store.storedOneRepMaxes.first()[lifter]?.get(exercise)?.kg
    fun workout(id: String, lifter: String) = SyncWorkout(id, lifter, BENCH, "Bench press", clock, "Old School", 3, 30, 40.5f, 60_000, "g", 120, 150)
}

class CloudSyncTest {

    /** Two devices with their own profile ids for the same person, both already with data. */
    private suspend fun pair(server: FakeServer): Pair<Device, Device> {
        val phone = Device(server, "default" to "Niels")
        phone.gateway.workouts = listOf(phone.workout("w1", "default"))
        phone.store.saveOneRepMax("default", BENCH, OneRepMax(80f, OneRepMaxSource.BENCHMARK, 500))
        phone.store.saveExerciseOneRepMax("default", BENCH, 82.5f)
        phone.store.saveRoutines(listOf(Routine("r1", "Push", listOf(BENCH), overridesKg = mapOf("default::$BENCH" to 30f))))
        val web = Device(server, "abc" to " niels ", "def" to "Anna")
        web.gateway.workouts = listOf(web.workout("w2", "def"))
        web.store.saveOneRepMax("abc", SQUAT, OneRepMax(120f, OneRepMaxSource.MANUAL, 600))
        phone.signIn(); web.signIn(); phone.round()
        return phone to web
    }

    @Test
    fun firstSignInMergesBothDevices() = runTest {
        val (phone, web) = pair(FakeServer())
        assertEquals(listOf("abc", "def"), web.gateway.profiles.map { it.id })
        assertEquals(setOf("w1", "w2"), web.gateway.workouts.map { it.id }.toSet())
        assertEquals("abc", web.gateway.workouts.first { it.id == "w1" }.lifterId)
        assertEquals(phone.gateway.workouts.first { it.id == "w1" }.copy(lifterId = "abc"), web.gateway.workouts.first { it.id == "w1" })
        assertEquals(80f, web.orm("abc", BENCH))
        assertEquals(82.5f, web.store.exerciseOneRepMaxes.first()["abc"]?.get(BENCH))
        assertEquals(mapOf("abc::$BENCH" to 30f), web.store.routines.first().single().overridesKg)

        val anna = phone.gateway.profiles.first { it.name == "Anna" }.id
        assertEquals(2, phone.gateway.profiles.size)
        assertEquals(anna, phone.gateway.workouts.first { it.id == "w2" }.lifterId)
        assertEquals(120f, phone.orm("default", SQUAT))
    }

    @Test
    fun aSyncedPairStaysQuiet() = runTest {
        val server = FakeServer()
        val (phone, web) = pair(server)
        web.round()
        val before = server.pushes
        repeat(3) { phone.round(); web.round() }
        assertEquals(before, server.pushes)
    }

    @Test
    fun aDeviceThatStoresLessDoesNotSendItBack() = runTest {
        val server = FakeServer()
        val phone = Device(server, "default" to "Niels")
        phone.gateway.lossy = true
        phone.signIn()
        val web = Device(server, "abc" to "Niels")
        web.gateway.workouts = listOf(web.workout("w2", "abc"))
        web.signIn(); phone.round()
        val before = server.pushes
        repeat(3) { phone.round(); web.round() }
        assertEquals(before, server.pushes)
        assertEquals(3, web.gateway.workouts.single().sets)
    }

    @Test
    fun editsAndDeletionsTravel() = runTest {
        val (phone, web) = pair(FakeServer())
        phone.store.saveOneRepMax("default", BENCH, OneRepMax(90f, OneRepMaxSource.MANUAL, 700))
        phone.gateway.workouts = phone.gateway.workouts.filter { it.id != "w1" }
        phone.store.saveRoutines(emptyList())
        phone.round(); web.round()
        assertEquals(90f, web.orm("abc", BENCH))
        assertEquals(listOf("w2"), web.gateway.workouts.map { it.id })
        assertTrue(web.store.routines.first().isEmpty())

        web.store.clearOneRepMax("abc", BENCH)
        web.gateway.profiles = web.gateway.profiles.filter { it.name != "Anna" }
        web.round(); phone.round()
        assertNull(phone.orm("default", BENCH))
        assertEquals(listOf("Niels"), phone.gateway.profiles.map { it.name })
        assertEquals(listOf("w2"), phone.gateway.workouts.map { it.id }, "a deleted profile's workouts stay")
    }

    @Test
    fun theLastChangeWinsAlsoWhenItSyncsFirst() = runTest {
        val server = FakeServer()
        val (phone, web) = pair(server)
        // The phone changes it offline, the web a moment later; the web syncs first.
        server.online = false
        phone.store.saveOneRepMax("default", BENCH, OneRepMax(85f, OneRepMaxSource.MANUAL, 1))
        phone.sync.round()
        assertNotNull(phone.sync.status.value.problem)
        server.online = true
        web.store.saveOneRepMax("abc", BENCH, OneRepMax(95f, OneRepMaxSource.MANUAL, 2))
        web.round(); phone.round(); web.round()
        assertEquals(95f, web.orm("abc", BENCH))
        assertEquals(95f, phone.orm("default", BENCH))
    }

    @Test
    fun aDeviceWithASlowClockCanStillChangeThings() = runTest {
        val server = FakeServer()
        val phone = Device(server, "p" to "Niels")
        val slow = Device(server, "s" to "Niels", offset = -900_000)
        phone.signIn(); slow.signIn()
        phone.store.saveOneRepMax("p", BENCH, OneRepMax(80f, OneRepMaxSource.MANUAL, 1))
        phone.round(); slow.round()
        slow.store.saveOneRepMax("s", BENCH, OneRepMax(100f, OneRepMaxSource.MANUAL, 1))
        slow.round(); phone.round()
        assertEquals(100f, phone.orm("p", BENCH))
    }

    @Test
    fun signingInOnANewPhoneNeverOverwritesTheCloud() = runTest {
        val server = FakeServer()
        val (phone, _) = pair(server)
        val new = Device(server, "default" to "Niels")
        new.store.saveRoutines(listOf(Routine("r1", "Old copy", emptyList())))
        new.signIn(); phone.round()
        assertEquals("Push", new.store.routines.first().single().name)
        assertEquals("Push", phone.store.routines.first().single().name)
    }

    @Test
    fun emptyStorageIsNotSentAsDeletions() = runTest {
        val server = FakeServer()
        val (phone, _) = pair(server)
        val rows = server.rows.values.count { it.data != null }
        phone.gateway.profiles = emptyList(); phone.gateway.workouts = emptyList()
        phone.sync.round()
        assertEquals(rows, server.rows.values.count { it.data != null })
    }

    @Test
    fun signingOutKeepsTheDataAndLaterChangesStillSync() = runTest {
        val server = FakeServer()
        val (phone, web) = pair(server)
        phone.sync.signOut()
        assertNull(phone.sync.status.value.email)
        assertFalse(phone.saved!!.contains("t-u1"))
        assertEquals(2, phone.gateway.workouts.size)
        phone.store.editRoutines { l -> l.map { it.copy(name = "Push day") } }
        phone.signIn(); web.round()
        assertEquals("Push day", web.store.routines.first().single().name)
    }

    @Test
    fun deletingTheAccountKeepsTheDevicesAndStartsClean() = runTest {
        val server = FakeServer()
        val (phone, web) = pair(server)
        assertNull(phone.sync.deleteAccount())
        assertNull(phone.saved)
        assertTrue(server.rows.isEmpty())
        web.sync.round()
        assertNull(web.sync.status.value.email)
        assertEquals(2, web.gateway.workouts.size)
        // A new account for the same address gets everything from this device again.
        web.signIn()
        assertEquals(2, server.rows.values.count { it.kind == "workout" })
    }

    @Test
    fun pinsAndSettingsAreNeverSent() = runTest {
        val server = FakeServer()
        val phone = Device(server, "default" to "Niels")
        phone.store.setPinHash("default", "secret-hash"); phone.store.setDefaultSets(7)
        phone.signIn()
        assertEquals(setOf("profile"), server.rows.values.map { it.kind }.toSet())
        assertFalse(phone.store.snapshot().values.any { it.toString().contains("t-u1") }, "the session isn't in a data export")
    }

    @Test
    fun proofOfWorkMatchesTheServersCheck() = runTest {
        val p = SyncApi.proofOfWork("a@b.nl", 5)
        val h = sha256("a@b.nl:5:${p.getValue("n").jsonPrimitive.long}".encodeToByteArray())
        assertEquals(0, h[0].toInt()); assertEquals(0, h[1].toInt())
    }
}
