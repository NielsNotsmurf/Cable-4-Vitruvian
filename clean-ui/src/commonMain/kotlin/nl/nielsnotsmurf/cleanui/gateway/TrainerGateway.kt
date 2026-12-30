package nl.nielsnotsmurf.cleanui.gateway

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import nl.nielsnotsmurf.cleanui.model.LiveWorkout
import nl.nielsnotsmurf.cleanui.model.EchoLevelChoice
import nl.nielsnotsmurf.cleanui.model.ExerciseCard
import nl.nielsnotsmurf.cleanui.model.CleanSettings
import nl.nielsnotsmurf.cleanui.model.ExerciseGuide
import nl.nielsnotsmurf.cleanui.model.LedScheme
import nl.nielsnotsmurf.cleanui.model.HistoryEntry
import nl.nielsnotsmurf.cleanui.model.LastPlan
import nl.nielsnotsmurf.cleanui.model.LiftRecord
import nl.nielsnotsmurf.cleanui.model.Lifter
import nl.nielsnotsmurf.cleanui.model.SetPlan
import nl.nielsnotsmurf.cleanui.model.TestAnchor
import nl.nielsnotsmurf.cleanui.model.TrainerConnection
import nl.nielsnotsmurf.cleanui.model.TrainingMode
import nl.nielsnotsmurf.cleanui.model.WeightUnit
import nl.nielsnotsmurf.cleanui.sync.SyncChanges
import nl.nielsnotsmurf.cleanui.sync.SyncSnapshot

/**
 * The only door between the Clean UI and the rest of the app.
 *
 * :app implements this on top of the existing BLE, profile, history and baseline code.
 * When the upstream code changes, only that implementation needs to follow.
 */
interface TrainerGateway {

    /** All local profiles. */
    val lifters: Flow<List<Lifter>>

    /** Profiles training right now, in rotation order. Never empty once profiles exist. */
    val activeLifterIds: Flow<List<String>>

    /** Choose who's training. Sets rotate through [lifterIds] in order. */
    fun setActiveLifters(lifterIds: List<String>)

    /** Creates a profile. */
    fun addLifter(name: String, colorArgb: Int)

    /** Deletes a profile (never the last one). Their workout history stays. */
    fun deleteLifter(lifterId: String)

    val connection: Flow<TrainerConnection>

    /** Drops the Bluetooth link to the trainer (the user tapped Disconnect). */
    fun disconnectTrainer() {}

    /** Connects to the trainer again (the user tapped "Not connected"), also in the middle of a workout. */
    fun connectTrainer() {}

    /** True where sets can run on a simulated trainer instead of a real one. */
    val canSimulate: Boolean get() = false

    /** Runs the coming sets on a simulated trainer, also with Bluetooth on, until the user connects a real one. */
    fun useSimulatedTrainer() {}

    /**
     * Live heart rate of whoever lifts next (the rotation's performer, else the active profile),
     * or null when that person has no sensor broadcasting.
     */
    val liveHeartRate: Flow<Int?> get() = flowOf(null)

    val weightUnit: Flow<WeightUnit>

    /** The exercise library. */
    val exercises: Flow<List<ExerciseCard>>

    /**
     * Each lifter's best completed sets, one per exercise, used to estimate a 1RM.
     * Keyed by lifter id.
     */
    val bestSetsByLifter: Flow<Map<String, List<LiftRecord>>>

    /**
     * A 1RM estimate for an exercise the lifter has never done, scaled from their
     * benchmark of a related exercise. Returns null when there is nothing to scale from.
     */
    suspend fun relatedOneRepMaxKg(lifterId: String, exercise: ExerciseCard): Float?

    /** Reps per set for an exercise the lifter has never configured (the app's Default reps setting). */
    val defaultReps: Int

    /** Mode, sets and rest this lifter used last time on [exercise], or null if never. */
    suspend fun lastPlan(lifterId: String, exercise: ExerciseCard): LastPlan?

    suspend fun toggleFavorite(exerciseId: String)

    /** The load this lifter used last time on [exercise], or null if they never did it. */
    suspend fun lastUsedLoadKg(lifterId: String, exercise: ExerciseCard): Float?

    /**
     * Configure and start the planned exercise. [onStarted] runs once the trainer is
     * connected and the first set is armed; the host then shows the lifting screen.
     */
    fun startExercise(plan: SetPlan, onStarted: () -> Unit, onFailed: (String) -> Unit)

    /**
     * Start several exercises back to back as one workout, in the order given. Loads per
     * lifter work as in [startExercise]. Hosts without routines start only the first.
     */
    fun startWorkout(name: String, plans: List<SetPlan>, onStarted: () -> Unit, onFailed: (String) -> Unit) =
        startExercise(plans.first(), onStarted, onFailed)

    /** Live state of the set on the trainer, or null when the host has none to share. */
    val liveWorkout: Flow<LiveWorkout?> get() = flowOf(null)

    /** A short line per personal record set during the workout, e.g. "Bench press · 40 kg × 8". */
    val personalRecords: Flow<String> get() = emptyFlow()

    /** Controls for the set on the trainer, used by the Clean lifting screen. */
    fun skipRest() {}
    /** Changes the load per cable while the set gets ready, counts down or does its warm-up reps. */
    fun adjustLiveWeight(perCableKg: Float) {}
    /** During rest or on the Continue screen: the target reps of the coming set and the later sets of that exercise. */
    fun adjustNextReps(reps: Int) {}
    /** During rest or on the Continue screen of an Echo exercise: its level for the coming and later sets. */
    fun adjustEchoLevel(level: EchoLevelChoice) {}
    /** During rest or on the Continue screen: the mode (and Echo's eccentric %) of the coming and later sets of this exercise. */
    fun adjustNextMode(mode: TrainingMode, eccentricPercent: Int) {}
    /** During rest or on the Continue screen: the coming set only runs as many reps as possible, or not. */
    fun setNextAmrap(amrap: Boolean) {}
    fun proceedFromSummary() {}
    fun stopWorkout() {}
    fun advanceToNextExercise() {}
    fun resetForNewWorkout() {}
    /** Ends the set being lifted now with the reps done so far and moves on as usual. */
    fun finishSetEarly() {}
    /** Starts the set being lifted over, so the warm-up reps set the range of motion again. */
    fun restartSet() {}
    /** During rest or on the Continue screen (also before the first set): the coming set moves [delta] sets forward (skip) or back (redo), across exercises. */
    fun moveSet(delta: Int) {}
    /** During rest: the coming set becomes the first set of the next (1) or previous (-1) exercise. */
    fun moveExercise(delta: Int) {}
    /** Loads per cable for the coming sets of [exerciseId], per lifter id, in set order. */
    fun setUpcomingLoads(exerciseId: String, loadsByLifter: Map<String, List<Float>>) {}

    /** Exercises of the 1RM test, in order: the main lift for each muscle group. */
    val oneRepMaxTestExercises: List<TestAnchor>

    /** How to do [exerciseId]: its description and demo video, or null if unknown. */
    suspend fun exerciseGuide(exerciseId: String): ExerciseGuide?

    /**
     * Load [kg] per cable for one strength-test attempt (3 reps) by [lifterId] alone. Unlike
     * [startExercise] this saves no per-exercise defaults. It does make [lifterId] the only
     * one training; the caller puts the previous lifters back with [setActiveLifters].
     */
    fun startSingleAttempt(
        lifterId: String,
        exercise: ExerciseCard,
        kg: Float,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit
    )

    /** Finished workouts for every profile, newest first. */
    val history: Flow<List<HistoryEntry>>

    /** Deletes workouts by [HistoryEntry.id]. */
    fun deleteWorkouts(ids: List<String>)

    /** Deletes every workout; profiles, 1RMs and routines stay. */
    fun deleteAllWorkouts() {}

    /** Names the platform in a data export ("android" or "web"); [exportData] only restores on the same one. */
    val dataPlatform: String get() = "unknown"

    /** Everything the host stores itself (profiles, workouts, plans, settings) as text, or null. */
    suspend fun exportData(): String? = null

    /** Restores text from [exportData]. False when it can't be read. */
    suspend fun importData(data: String): Boolean = false

    /** The profiles and workouts stored right now, for cloud sync. Read from storage, not from a cached list. */
    suspend fun syncSnapshot(): SyncSnapshot

    /** Stores changes from the cloud; returns once they're saved. The last profile is never deleted. */
    suspend fun applySync(changes: SyncChanges)

    /** Adds workouts from another app; ids that are already here are skipped. False when they can't be saved. */
    suspend fun importWorkouts(workouts: List<HistoryEntry>): Boolean = false

    val settings: Flow<CleanSettings>

    /** Saves the settings that differ from the current ones. */
    fun updateSettings(transform: (CleanSettings) -> CleanSettings)

    val ledSchemes: List<LedScheme>

    /** Sends an LED colour scheme to the trainer. */
    fun setLedScheme(index: Int)

    /** Hand back to the classic UI (for screens the Clean UI doesn't have yet). */
    fun switchToClassicUi()
}
