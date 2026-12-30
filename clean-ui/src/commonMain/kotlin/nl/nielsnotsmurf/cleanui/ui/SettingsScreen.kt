package nl.nielsnotsmurf.cleanui.ui

import nl.nielsnotsmurf.cleanui.logic.DropSet
import nl.nielsnotsmurf.cleanui.platform.formatClock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import nl.nielsnotsmurf.cleanui.sound.clickSounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import nl.nielsnotsmurf.cleanui.ui.components.rememberFeedbackUrl
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.nielsnotsmurf.cleanui.model.CleanSettings
import nl.nielsnotsmurf.cleanui.model.LedBrightness
import nl.nielsnotsmurf.cleanui.model.LedScheme
import nl.nielsnotsmurf.cleanui.model.WeightUnit
import nl.nielsnotsmurf.cleanui.sync.CLOUD_SYNC
import nl.nielsnotsmurf.cleanui.sync.SyncStatus
import nl.nielsnotsmurf.cleanui.theme.CleanColors
import nl.nielsnotsmurf.cleanui.ui.components.CleanFilterChip
import nl.nielsnotsmurf.cleanui.ui.components.ConnectionPill
import nl.nielsnotsmurf.cleanui.ui.components.SectionLabel
import nl.nielsnotsmurf.cleanui.ui.components.Stepper
import nl.nielsnotsmurf.cleanui.ui.tour.TourTargets
import nl.nielsnotsmurf.cleanui.ui.tour.tourTarget
import nl.nielsnotsmurf.cleanui.platform.DateFormatter

/**
 * Settings, from personal to technical: account, people, training, sound and video,
 * trainer, help, data, and the developer tools folded away under Advanced.
 */
@Composable
fun SettingsScreen(
    state: CleanUiState,
    settings: CleanSettings,
    account: AccountState,
    ledSchemes: List<LedScheme>,
    /** The scheme picked last, or -1. */
    ledIndex: Int,
    onUpdate: ((CleanSettings) -> CleanSettings) -> Unit,
    onLedScheme: (Int) -> Unit,
    ledBrightness: LedBrightness,
    onLedBrightness: (LedBrightness) -> Unit,
    uiSounds: Boolean,
    onUiSounds: (Boolean) -> Unit,
    onProfiles: () -> Unit,
    onSetPin: () -> Unit,
    onChangePin: () -> Unit,
    onRemovePin: () -> Unit,
    onSwitchAccount: () -> Unit,
    onStartTour: () -> Unit,
    onPairHeartRate: ((lifterId: String) -> Unit)?,
    onData: () -> Unit,
    sync: SyncStatus,
    onSync: () -> Unit,
    onConnectionLogs: () -> Unit,
    onProtocolTester: () -> Unit,
    onSwitchToClassic: () -> Unit,
    onDisconnect: () -> Unit = {},
    onConnect: () -> Unit = {},
    onSimulate: (() -> Unit)? = null
) {
    val me = state.lifters.firstOrNull { it.id == account.signedInId }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showHeartRateGuide by rememberSaveable { mutableStateOf(false) }
    val dateFormat = remember { DateFormatter("d MMM yyyy") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            ConnectionPill(state.connection, onDisconnect, onConnect, onSimulate)
        }

        if (me != null) {
            SectionLabel("Account", Modifier.padding(top = 8.dp))
            Group(Modifier.tourTarget(TourTargets.ACCOUNT)) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(me.color), contentAlignment = Alignment.Center) {
                        Text(me.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(me.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (account.hasPin(me.id)) "PIN on. Asked when the app opens as you." else "No PIN. Anyone with this phone can open your account.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (account.hasPin(me.id)) {
                    LinkRow("Change PIN", "Type the current one, then a new one", onChangePin)
                    LinkRow("Remove PIN", "Your history becomes visible to everyone on this phone", onRemovePin)
                } else {
                    LinkRow("Set a PIN", "Keep your history, 1RMs and heart rate private", onSetPin)
                }
                LinkRow("Switch account", "Locks the app and asks who's training", onSwitchAccount)
            }
        }

        SectionLabel("People", Modifier.padding(top = 8.dp))
        Group(Modifier.tourTarget(TourTargets.SETTINGS_PROFILES)) {
            val sensors = state.lifters.count { it.lifter.heartRateSensor != null }
            LinkRow(
                "Profiles and heart rate",
                "${state.lifters.size} profiles · " + if (sensors == 0) "no heart rate sensors" else "$sensors heart rate sensor" + if (sensors > 1) "s" else "",
                onProfiles
            )
        }

        SectionLabel("Training", Modifier.padding(top = 8.dp))
        Group {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Weight unit", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                CleanFilterChip("kg", selected = settings.unit == WeightUnit.KG, onClick = { onUpdate { it.copy(unit = WeightUnit.KG) } })
                CleanFilterChip("lb", selected = settings.unit == WeightUnit.LB, onClick = { onUpdate { it.copy(unit = WeightUnit.LB) } })
            }
            Stepper(
                "Sets per exercise", settings.defaultSets.toString(),
                onMinus = { onUpdate { it.copy(defaultSets = (it.defaultSets - 1).coerceAtLeast(1)) } },
                onPlus = { onUpdate { it.copy(defaultSets = (it.defaultSets + 1).coerceAtMost(10)) } },
                modifier = Modifier.padding(vertical = 10.dp)
            )
            Stepper(
                "Rest between sets", formatClock(settings.defaultRestSeconds),
                onMinus = { onUpdate { it.copy(defaultRestSeconds = (it.defaultRestSeconds - 15).coerceAtLeast(15)) } },
                onPlus = { onUpdate { it.copy(defaultRestSeconds = (it.defaultRestSeconds + 15).coerceAtMost(600)) } },
                modifier = Modifier.padding(vertical = 10.dp)
            )
            Stepper(
                "Reps per set", settings.defaultReps.toString(),
                onMinus = { onUpdate { it.copy(defaultReps = (it.defaultReps - 1).coerceAtLeast(1)) } },
                onPlus = { onUpdate { it.copy(defaultReps = (it.defaultReps + 1).coerceAtMost(50)) } },
                modifier = Modifier.padding(vertical = 10.dp)
            )
            Toggle("AMRAP by default", "New sets go to failure; the set stops when you can't finish a rep", settings.defaultAmrap) { v ->
                onUpdate { it.copy(defaultAmrap = v) }
            }
            Toggle(
                "Old School resistance ramp (experimental)",
                "Uses Eccentric Only's slow-drop setting in Old School. Untested on the trainer, so start with a low weight",
                settings.oldSchoolRamp
            ) { v -> onUpdate { it.copy(oldSchoolRamp = v) } }
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("Old School eccentric load (experimental)", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Load on the way down, like Echo. At 130% a 10 kg lift should pull 13 kg down. Untested on the trainer; 100% changes nothing",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(100, 110, 120, 130, 150).forEach { pct ->
                        CleanFilterChip("$pct%", selected = settings.oldSchoolEccentricPercent == pct, onClick = { onUpdate { it.copy(oldSchoolEccentricPercent = pct) } })
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text("Old School drop sets (experimental)", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "When you can't finish a rep and rest at the bottom, the load drops by this amount and the set carries on (up to ${DropSet.MAX_DROPS} drops). The set counts as one set with all reps added up",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropSet.options(settings.unit).indices.forEach { i ->
                        CleanFilterChip(DropSet.label(i, settings.unit), selected = settings.dropSetIndex == i, onClick = { onUpdate { it.copy(dropSetIndex = i) } })
                    }
                }
            }
            Stepper(
                "Warm-up reps (set the range of motion)", settings.warmupReps.toString(),
                onMinus = { onUpdate { it.copy(warmupReps = (it.warmupReps - 1).coerceAtLeast(1)) } },
                onPlus = { onUpdate { it.copy(warmupReps = (it.warmupReps + 1).coerceAtMost(3)) } },
                modifier = Modifier.padding(vertical = 10.dp)
            )
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                Text("Training load · % of 1RM", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("${settings.defaultPercent}%", style = MaterialTheme.typography.titleLarge)
            }
            Slider(
                value = settings.defaultPercent.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(defaultPercent = (v / 5f).roundToInt() * 5) } },
                valueRange = 30f..100f,
                steps = 13,
                colors = SliderDefaults.colors(
                    thumbColor = CleanColors.Accent,
                    activeTrackColor = CleanColors.Accent,
                    inactiveTrackColor = CleanColors.Line,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                )
            )
            Toggle("Autoplay", "Start the next set by itself after rest", settings.autoplay) { v -> onUpdate { it.copy(autoplay = v) } }
            Toggle("Stop at top", "End sets at the top of the last rep instead of the bottom", settings.stopAtTop) { v -> onUpdate { it.copy(stopAtTop = v) } }
        }

        SectionLabel("Sound and video", Modifier.padding(top = 8.dp))
        Group {
            Toggle("Menu sounds", "Bops and boops for taps and screens", uiSounds, onUiSounds)
            Toggle("Workout beeps", "Countdown, reps, set done and rest", settings.beeps) { v -> onUpdate { it.copy(beeps = v) } }
            Toggle("Exercise videos", "Demo clips in Set setup and the 1RM test", settings.videos) { v -> onUpdate { it.copy(videos = v) } }
        }

        if (ledSchemes.isNotEmpty()) {
            SectionLabel("Trainer lights", Modifier.padding(top = 8.dp))
            Group {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ledSchemes.forEachIndexed { i, scheme ->
                        val c = Color(scheme.colorsArgb.firstOrNull() ?: 0xFF888888.toInt())
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(if (i == ledIndex) Modifier.border(3.dp, CleanColors.Ink, CircleShape) else Modifier)
                                .clickable(role = Role.RadioButton) { onLedScheme(i) }
                        )
                    }
                }
                Text(
                    if (ledIndex >= 0) "${ledSchemes[ledIndex].name} is sent to the trainer and colours the app." else "Tap a colour to send it to the trainer. The app takes on the same colour.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedBrightness.entries.forEach { level ->
                        FilterChip(
                            selected = level == ledBrightness,
                            onClick = { onLedBrightness(level) },
                            label = { Text(level.label) }
                        )
                    }
                }
            }
        }

        SectionLabel("Help", Modifier.padding(top = 8.dp))
        Group(Modifier.tourTarget(TourTargets.SETTINGS_HELP)) {
            val tour = me?.let { account.tour(it.id) } ?: TourStatus.NotSeen
            LinkRow(
                "App tour",
                when (tour) {
                    is TourStatus.Done -> "Watched on ${dateFormat.format(tour.at)}. Watch it again"
                    is TourStatus.Skipped -> "Skipped. Arrows walk you through every screen"
                    TourStatus.NotSeen -> "Arrows walk you through every screen"
                },
                onStartTour
            )
            LinkRow("Heart rate setup", "Broadcast from a Garmin watch, or use a chest strap", { showHeartRateGuide = true })
            val feedbackUrl = rememberFeedbackUrl()
            val uriHandler = LocalUriHandler.current
            LinkRow("Help and support", "Answers and contact on the Cable website", { uriHandler.openUri(SUPPORT_URL) })
            LinkRow("Send feedback", "Report a problem or share an idea on GitHub", {
                uriHandler.openUri(feedbackUrl)
            })
            // Google Play only allows payments through Play billing, so its build shows no price or donation links.
            if (!Distribution.playStore) {
                InfoRow("Price", "Cable is free, versus €35 a month for the official Vitruvian app")
                LinkRow(
                    "Support Cable",
                    "Donate on GoFundMe, no account needed; about €200 brings it to TestFlight (iPhone) and the Play Store",
                    { uriHandler.openUri(DONATE_URL) }
                )
                LinkRow("Sponsor on GitHub", "If you'd rather give through GitHub Sponsors", { uriHandler.openUri(SPONSOR_URL) })
            }
            LinkRow("Privacy policy", "What Cable stores, and what it never collects", { uriHandler.openUri(PRIVACY_URL) })
            // Trademark notice (Google Play impersonation policy): Vitruvian names are used only to say what Cable works with.
            InfoRow("About", "Cable is an unofficial, independent app for the Vitruvian V-Form and Trainer+. It is not affiliated with or endorsed by Vitruvian.")
        }

        SectionLabel("Data", Modifier.padding(top = 8.dp))
        Group {
            if (CLOUD_SYNC) {
                LinkRow(
                    "Sync between devices",
                    when {
                        sync.problem != null -> sync.problem
                        sync.email != null -> "On, as ${sync.email}"
                        else -> "Optional and free: your workouts on every phone, tablet and browser"
                    },
                    onSync
                )
            }
            LinkRow("Export and import", "Save your profiles, workouts, routines, 1RMs and settings to a file, or load them", onData)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { showAdvanced = !showAdvanced }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel("Advanced", Modifier.weight(1f))
            Text(if (showAdvanced) "Hide" else "Show", style = MaterialTheme.typography.bodySmall)
        }
        if (showAdvanced) {
            Group {
                LinkRow("Connection logs", "Bluetooth events, search and export", onConnectionLogs)
                LinkRow("Protocol tester", "For debugging the trainer connection", onProtocolTester)
                // The classic layout still plays the official library videos, so the Play build leaves it out.
                if (!Distribution.playStore) {
                    LinkRow("Switch to the classic layout", "You can switch back from its Settings", onSwitchToClassic)
                }
            }
        }
    }

    if (showHeartRateGuide) {
        AlertDialog(
            onDismissRequest = { showHeartRateGuide = false },
            modifier = Modifier.clickSounds(),
            containerColor = CleanColors.Background,
            title = { Text("Heart rate setup") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { HeartRateSteps() } },
            confirmButton = {
                if (me != null && onPairHeartRate != null) {
                    TextButton(onClick = { showHeartRateGuide = false; onPairHeartRate(me.id) }) { Text("Pair for ${me.name}") }
                } else {
                    TextButton(onClick = { showHeartRateGuide = false }) { Text("OK") }
                }
            },
            dismissButton = {
                if (me != null && onPairHeartRate != null) {
                    TextButton(onClick = { showHeartRateGuide = false }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.5.dp, CleanColors.Line, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) { content() }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = CleanColors.Accent, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun InfoRow(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CleanColors.Muted)
    }
}

/** Help and contact on the Cable website (website/worker.mjs). This page has no donation links, as Google Play requires. */
const val SUPPORT_URL = "https://cable.nielsscholtes.nl/support"

/** The privacy policy, on the Cable website (website/worker.mjs). Linked from Settings and the Play listing. */
const val PRIVACY_URL = "https://cable.nielsscholtes.nl/privacy"

/** Where this build is installed from. The Android app sets it at start-up from BuildConfig. */
object Distribution {
    /** True in the Google Play build: no external payment or donation links. */
    var playStore: Boolean = false

    /** False in the iOS app: its canvas stops at the safe area, where the glow would show as a hard frame. */
    var edgeGlow: Boolean = true

    /** Set in copies from outside the stores (GitHub APK, web page): the store to move to. Null in the store builds. */
    var storeMove: StoreMove? = null
}

/** GitHub Sponsors, for people who use GitHub. Shown in Settings on the app and the web. */
const val SPONSOR_URL = "https://github.com/sponsors/NielsNotsmurf"

/** GoFundMe, for donations without a GitHub account. The main donation link on the app and the web. */
const val DONATE_URL = "https://gofund.me/0a5d05a21"
