package nl.nielsnotsmurf.cleanui.sync

/** A profile as cloud sync carries it. PINs and heart rate sensors stay on the device. */
data class SyncProfile(val id: String, val name: String, val colorArgb: Int)

/** A finished workout in a form both the Android app and the web can store. */
data class SyncWorkout(
    val id: String,
    val lifterId: String,
    val exerciseId: String,
    val exerciseName: String,
    val timestamp: Long,
    val mode: String,
    val sets: Int,
    val reps: Int,
    /** Heaviest load per cable; null for Echo. */
    val topKg: Float?,
    val durationMs: Long,
    val groupId: String,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null
)

/** What the host (the app's database, or the browser's storage) holds right now. */
class SyncSnapshot(val profiles: List<SyncProfile>, val workouts: List<SyncWorkout>)

/** Changes from the cloud for the host to store. Existing ids are overwritten. */
class SyncChanges(
    val profiles: List<SyncProfile> = emptyList(),
    val deletedProfiles: List<String> = emptyList(),
    val workouts: List<SyncWorkout> = emptyList(),
    val deletedWorkouts: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = profiles.isEmpty() && deletedProfiles.isEmpty() && workouts.isEmpty() && deletedWorkouts.isEmpty()
}

/** What the sync screen shows. [email] is null when nobody is signed in. */
data class SyncStatus(
    val email: String? = null,
    val syncing: Boolean = false,
    val lastSyncAt: Long? = null,
    /** Why the last round didn't finish, in words for the user. */
    val problem: String? = null
)
