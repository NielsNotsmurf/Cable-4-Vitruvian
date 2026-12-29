package nl.nielsnotsmurf.cleanui.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.data.rememberDataFiles
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.platform.nowMillis
import nl.nielsnotsmurf.cleanui.sound.clickSounds
import nl.nielsnotsmurf.cleanui.theme.CleanColors
import nl.nielsnotsmurf.cleanui.ui.components.PrimaryButton
import nl.nielsnotsmurf.cleanui.ui.components.SectionLabel

const val APP_STORE_URL = "https://apps.apple.com/app/id6847104797"
const val GOOGLE_PLAY_URL = "https://play.google.com/store/apps/details?id=nl.nielsnotsmurf.cable"

/**
 * Where a copy that didn't come from a store sends its user ([Distribution.storeMove]).
 * [backUpFirst]: the data disappears with this app, so the store only opens after an export.
 */
enum class StoreMove(val store: String, val url: String, val backUpFirst: Boolean, val steps: List<String>) {
    /** The APK from GitHub. Google signs the Play build with another key, so it can't install over this one. */
    APK(
        "Google Play", GOOGLE_PLAY_URL, true,
        listOf(
            "Export your data with the button below and save the file in Downloads or Google Drive.",
            "Take a screenshot of these steps: they go away together with this app.",
            "Uninstall this app. If you use Obtainium, remove Cable there too.",
            "Open Google Play, search for \"Cable: Home Gym Workout Log\" and install it.",
            "Open the new app, go to Settings, Export and import, tap Import data and pick your file. Then choose your own profile under Who's training."
        )
    ),
    WEB_IPHONE(
        "the App Store", APP_STORE_URL, false,
        listOf(
            "Export your data with the button below and choose Save to Files.",
            "Check in the Files app that the cable-data file is there. If it isn't, stay here for now; nothing is lost.",
            "Install Cable from the App Store and open it.",
            "In the new app, go to Settings, Export and import, tap Import data and pick your file. Then choose your own profile under Who's training."
        )
    ),
    WEB_ANDROID(
        "Google Play", GOOGLE_PLAY_URL, false,
        listOf(
            "Export your data with the button below. The file lands in Downloads.",
            "Install Cable from Google Play and open it.",
            "In the new app, go to Settings, Export and import, tap Import data and pick your file. Then choose your own profile under Who's training."
        )
    ),
    /** A computer: the app goes on a phone or tablet, so both stores are offered. */
    WEB_DESKTOP(
        "the App Store", APP_STORE_URL, false,
        listOf(
            "Export your data with the button below. The file lands in Downloads.",
            "Send the cable-data file to your phone or tablet, for example by email or a cloud drive.",
            "Install Cable there from the App Store or Google Play and open it.",
            "In the new app, go to Settings, Export and import, tap Import data and pick your file. Then choose your own profile under Who's training."
        )
    );

    /** The name in the notices. */
    val where: String get() = if (this == WEB_DESKTOP) "the App Store and Google Play" else store
}

private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

/** Shown at start-up, and again a week after it was closed, for as long as this copy is in use. */
@Composable
fun StoreMovePrompt(move: StoreMove, store: CleanUiStore, onOpen: () -> Unit) {
    var handled by rememberSaveable { mutableStateOf(false) }
    if (handled) return
    val scope = rememberCoroutineScope()

    fun close() {
        handled = true
        scope.launch { store.setStoreMoveNext(nowMillis() + WEEK_MS) }
    }

    AlertDialog(
        onDismissRequest = ::close,
        modifier = Modifier.clickSounds(),
        containerColor = CleanColors.Background,
        title = { Text("Cable is now in ${move.where}") },
        text = {
            Text(
                "Switch to the ${when (move) {
                    StoreMove.WEB_IPHONE -> "App Store version"
                    StoreMove.WEB_DESKTOP -> "app on your phone or tablet"
                    else -> "Google Play version"
                }}: still free, and it updates by itself. " +
                    "Your workouts, routines and 1RMs can come along. We'll show you how, step by step."
            )
        },
        confirmButton = {
            TextButton(onClick = { close(); onOpen() }) {
                Text("Show me how", fontWeight = FontWeight.SemiBold, color = CleanColors.Accent)
            }
        },
        dismissButton = { TextButton(onClick = ::close) { Text("Later") } }
    )
}

/** The reminder on the Train screen. It stays until the user has moved. */
@Composable
fun StoreMoveCard(move: StoreMove, onOpen: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CleanColors.AccentSoft)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Cable is now in ${move.where}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Tap to switch and take your data along.", style = MaterialTheme.typography.bodyMedium)
    }
}

/** The steps to the store version, with the export right there so no history gets lost. */
@Composable
fun StoreMoveScreen(move: StoreMove, gateway: TrainerGateway, store: CleanUiStore) {
    val scope = rememberCoroutineScope()
    val files = rememberDataFiles()
    val uriHandler = LocalUriHandler.current
    var busy by remember { mutableStateOf(false) }
    var exported by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (move.backUpFirst) Text(
            "Uninstalling this app deletes everything in it. Export your data first.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = CleanColors.AccentInk
        ) else Text(
            "The new app starts empty. Bring your data with you; it also stays in this browser.",
            style = MaterialTheme.typography.bodyLarge
        )
        SectionLabel("How to switch", Modifier.padding(top = 8.dp))
        move.steps.forEachIndexed { i, step ->
            Text("${i + 1}. $step", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
        }
        PrimaryButton("Export my data", accent = !exported, loading = busy, onClick = {
            scope.launch {
                busy = true
                message = runCatching {
                    if (exportPersonalData(gateway, store, files)) { exported = true; "Data exported." } else "Nothing was saved. Try again."
                }.getOrElse { "Export failed." }
                busy = false
            }
        })
        message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
        PrimaryButton(
            "Open ${move.store}",
            accent = exported,
            enabled = exported || !move.backUpFirst,
            onClick = { uriHandler.openUri(move.url) }
        )
        if (move == StoreMove.WEB_DESKTOP) PrimaryButton("Open Google Play", accent = exported, onClick = { uriHandler.openUri(GOOGLE_PLAY_URL) })
        if (move.backUpFirst && !exported) Text("Opens after you've exported your data.", style = MaterialTheme.typography.bodySmall)
    }
}
