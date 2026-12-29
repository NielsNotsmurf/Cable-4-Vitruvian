package nl.nielsnotsmurf.cleanui.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway

/** This build has no cloud sync: its code isn't in this repository (see clean-ui/build.gradle.kts). */
const val CLOUD_SYNC = false

/** Stands in for the real one and does nothing. */
class CloudSync internal constructor() {
    val status: StateFlow<SyncStatus> = MutableStateFlow(SyncStatus())
    suspend fun run() = Unit
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun rememberCloudSync(store: CleanUiStore, gateway: TrainerGateway): CloudSync = remember { CloudSync() }
