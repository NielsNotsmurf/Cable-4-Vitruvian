package nl.nielsnotsmurf.cleanui.sync

import androidx.compose.runtime.Composable
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway

internal expect fun sha256(bytes: ByteArray): ByteArray

/** One private text file (Android) or localStorage entry (web) for [SyncState]. */
interface SyncStorage {
    suspend fun read(): String?
    /** Null removes it. */
    suspend fun write(text: String?)
}

/** The app's one [CloudSync]. */
@Composable
expect fun rememberCloudSync(store: CleanUiStore, gateway: TrainerGateway): CloudSync
