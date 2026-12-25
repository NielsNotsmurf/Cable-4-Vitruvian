package nl.nielsnotsmurf.cleanui.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.model.LivePhase
import nl.nielsnotsmurf.cleanui.platform.nowMillis
import nl.nielsnotsmurf.cleanui.platform.secureRandomBytes

/** What the sync screen shows. [email] is null when nobody is signed in. */
data class SyncStatus(
    val email: String? = null,
    val syncing: Boolean = false,
    val lastSyncAt: Long? = null,
    /** Why the last round didn't finish, in words for the user. */
    val problem: String? = null
)

/**
 * Optional sign-in and sync between a person's devices. Without signing in it does nothing and
 * makes no requests.
 */
class CloudSync internal constructor(
    private val store: CleanUiStore,
    private val gateway: TrainerGateway,
    private val storage: SyncStorage,
    http: HttpSender,
    private val now: () -> Long = ::nowMillis,
    newId: () -> String = ::randomSyncId
) {
    private val api = SyncApi(http)
    private val engine = SyncEngine(api, SyncData(store, gateway, newId), now) { storage.write(it.encode()) }
    private val lock = Mutex()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status

    /** E-mails a sign-in code. Null when it was sent, else what went wrong. */
    suspend fun requestCode(email: String): String? = attempt { api.requestCode(clean(email)) }

    /** Signs in with the code from the e-mail and syncs. Null when it worked. */
    suspend fun signIn(email: String, code: String): String? = attempt {
        val address = clean(email)
        val session = api.verify(address, code.trim())
        lock.withLock {
            // Signed in to the same account before: carry on where it stopped, with the changes made since.
            val state = SyncState.decode(storage.read())?.takeIf { it.user == session.user }
                ?.signedIn(address, session.token) ?: SyncState(address, session.token, session.user)
            storage.write(state.encode())
            _status.value = SyncStatus(address, lastSyncAt = state.lastSyncAt)
        }
        syncNow()
    }

    /** Everything stays on this device; only the sync stops. */
    suspend fun signOut() = lock.withLock {
        val state = SyncState.decode(storage.read()) ?: return@withLock
        // Also without a connection: the session then runs out by itself.
        if (state.token.isNotEmpty()) runCatching { api.logout(state.token) }
        storage.write(state.signedIn(state.email, "").encode())
        _status.value = SyncStatus()
    }

    /** Deletes the account and its cloud copy. What's on this device stays. Null when it worked. */
    suspend fun deleteAccount(): String? = lock.withLock {
        attempt {
            val state = SyncState.decode(storage.read()) ?: return@attempt
            api.deleteAccount(state.token)
            storage.write(null)
            _status.value = SyncStatus()
        }
    }

    fun syncNow() { wake.trySend(Unit) }

    /** Keeps this device in sync while the app is open: at the start, after changes and every few minutes. */
    suspend fun run() = coroutineScope {
        lock.withLock {
            SyncState.decode(storage.read())?.takeIf { it.token.isNotEmpty() }?.let {
                _status.value = SyncStatus(it.email, lastSyncAt = it.lastSyncAt)
            }
        }
        launch { merge<Any?>(store.changes, gateway.history, gateway.lifters).collect { syncNow() } }
        while (true) {
            withTimeoutOrNull(EVERY_MS) { wake.receive() }
            // Lets a burst of changes settle into one round.
            delay(SETTLE_MS)
            wake.tryReceive()
            if (_status.value.email == null) continue
            // Not in the middle of a workout: profiles and loads shouldn't change under the lifter.
            gateway.liveWorkout.first { it == null || it.phase == LivePhase.FINISHED }
            round()
        }
    }

    internal suspend fun round() = lock.withLock {
        val state = SyncState.decode(storage.read())?.takeIf { it.token.isNotEmpty() } ?: return@withLock
        _status.value = _status.value.copy(syncing = true)
        try {
            engine.sync(state)
            _status.value = SyncStatus(state.email, lastSyncAt = state.lastSyncAt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val code = (e as? SyncException)?.code
            if (code == "unauthorized") {
                storage.write(state.signedIn(state.email, "").encode())
                _status.value = SyncStatus(problem = "You've been signed out. Sign in again to keep syncing.")
            } else {
                _status.value = _status.value.copy(syncing = false, problem = message(code))
            }
        }
    }

    private suspend fun attempt(block: suspend () -> Unit): String? = try {
        block()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        message((e as? SyncException)?.code)
    }

    private fun message(code: String?): String = when (code) {
        "offline" -> "No connection. Your data is safe on this device and syncs later."
        "bad_email" -> "That e-mail address doesn't look right."
        "invalid_code" -> "That code is wrong or has expired. After 5 tries you need a new one."
        "rate_limited" -> "Too many tries. Wait an hour and try again."
        "bot_check" -> "The check failed. Is this device's clock right?"
        "unauthorized" -> "You've been signed out. Sign in again."
        else -> "That didn't work. Try again in a moment."
    }

    private fun clean(email: String) = email.trim().lowercase()

    private companion object {
        const val EVERY_MS = 5L * 60 * 1000
        const val SETTLE_MS = 3_000L
    }
}

internal fun randomSyncId(): String {
    val hex = secureRandomBytes(16).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    return listOf(hex.substring(0, 8), hex.substring(8, 12), hex.substring(12, 16), hex.substring(16, 20), hex.substring(20)).joinToString("-")
}
