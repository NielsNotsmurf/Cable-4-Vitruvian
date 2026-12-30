package nl.nielsnotsmurf.cleanui.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.data.DataFiles
import nl.nielsnotsmurf.cleanui.data.PersonalData
import nl.nielsnotsmurf.cleanui.data.PhoenixData
import nl.nielsnotsmurf.cleanui.data.rememberDataFiles
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.logic.LoadCalculator
import nl.nielsnotsmurf.cleanui.model.OneRepMax
import nl.nielsnotsmurf.cleanui.model.OneRepMaxSource
import nl.nielsnotsmurf.cleanui.platform.formatDate
import nl.nielsnotsmurf.cleanui.platform.nowMillis
import nl.nielsnotsmurf.cleanui.theme.CleanColors
import nl.nielsnotsmurf.cleanui.ui.components.PrimaryButton
import nl.nielsnotsmurf.cleanui.ui.components.SectionLabel

/**
 * Settings, Your data: export everything to one file, import it again (on this or another
 * device), and delete all workouts. The same screen on Android and the web.
 */
@Composable
fun DataScreen(
    gateway: TrainerGateway,
    store: CleanUiStore,
    /** Signed in to cloud sync: deleting workouts deletes them on every device. */
    synced: Boolean = false,
    /** During onboarding: only the import, and what to do once it worked. */
    onImported: (() -> Unit)? = null,
    /** Platform extras below the data options (the web's usage counts and install guide). */
    extras: (@Composable () -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val files = rememberDataFiles()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<PersonalData.Parsed?>(null) }
    var phoenix by remember { mutableStateOf<PhoenixData.File?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val picked by files.picked.collectAsState()

    LaunchedEffect(picked) {
        val file = picked ?: return@LaunchedEffect
        files.clearPicked()
        val text = file.text
        if (text != null && PhoenixData.isPhoenix(text)) {
            pending = null
            phoenix = runCatching { PhoenixData.decode(text, gateway.exercises.first { it.isNotEmpty() }) }.getOrNull()
            message = if (phoenix == null) "That Project Phoenix backup couldn't be read." else null
            return@LaunchedEffect
        }
        phoenix = null
        val parsed = text?.let { PersonalData.decode(it) }
        when {
            text == null -> message = "That file couldn't be opened. Save it to your phone's Downloads and try again."
            parsed == null -> message = "That file isn't a Cable data export or a Project Phoenix backup."
            else -> { pending = parsed; message = null }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onImported == null) SectionLabel("Export and import", Modifier.padding(top = 8.dp))
        Text(
            if (onImported != null) "Pick the cable-data file you exported from your other Cable, or a Project Phoenix backup. " +
                "Your profiles, workouts, 1RMs, routines and settings come back as they were."
            else "One file with every profile, PIN, 1RM, routine, workout and setting. Keep it somewhere safe, " +
                "or import it on a new phone or in another browser.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (onImported == null) PrimaryButton("Export my data", loading = busy, onClick = {
            scope.launch {
                busy = true
                message = runCatching {
                    if (exportPersonalData(gateway, store, files)) "Data exported." else null
                }.getOrElse { "Export failed." }
                busy = false
            }
        })
        val toImport = pending
        val fromPhoenix = phoenix
        if (fromPhoenix != null) {
            Text(
                "Import this Project Phoenix backup? It has ${count(fromPhoenix.workouts.size, "workout")}, " +
                    "${count(fromPhoenix.routines.size, "routine")} and ${count(fromPhoenix.oneRepMaxes.values.sumOf { it.size }, "1RM")}. " +
                    "They are added to what you have; nothing here is replaced.",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            PrimaryButton("Yes, import it", accent = true, loading = busy, onClick = {
                scope.launch {
                    busy = true
                    message = runCatching { importPhoenix(gateway, store, fromPhoenix).also { onImported?.invoke() } }.getOrElse { "Import failed." }
                    phoenix = null
                    busy = false
                }
            })
            PrimaryButton("Cancel", onClick = { phoenix = null })
        } else if (toImport == null) {
            PrimaryButton(if (onImported != null) "Choose file" else "Import data", accent = onImported != null, enabled = !busy, onClick = { message = null; files.pick() })
        } else {
            val samePlatform = toImport.host != null && toImport.platform == gateway.dataPlatform
            Text(
                if (samePlatform) "Import this file? Profiles, workouts and routines are added; settings and 1RMs from the file replace the ones here."
                else if (toImport.workouts.isNotEmpty()) "Import this file? It has ${count(toImport.workouts.size, "workout")}. Profiles, workouts and routines are added; settings and 1RMs from the file replace the ones here."
                else "This file has no workouts that can move to this app. Its profiles, 1RMs, PINs, routines and settings are imported.",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            PrimaryButton("Yes, import it", accent = true, loading = busy, onClick = {
                scope.launch {
                    busy = true
                    // From another platform: recreate its profiles by name, so their 1RMs and routine loads land on them.
                    val ids = if (samePlatform) emptyMap() else runCatching { matchLifters(gateway, toImport.lifters) }.getOrDefault(emptyMap())
                    val hostOk = runCatching {
                        if (samePlatform) gateway.importData(toImport.host!!)
                        else toImport.workouts.isEmpty() || gateway.importWorkouts(
                            toImport.workouts.map { it.copy(lifterId = ids[it.lifterId] ?: it.lifterId) }
                        )
                    }.getOrDefault(false)
                    val cleanOk = runCatching { store.restore(PersonalData.remap(toImport.clean, ids)) }.isSuccess
                    message = when {
                        !cleanOk -> "The file was read, but its routines, 1RMs and settings couldn't be saved."
                        hostOk -> "Data imported."
                        else -> "Routines, settings and 1RMs imported, but the workouts couldn't be read."
                    }
                    pending = null
                    busy = false
                    if (cleanOk && hostOk) onImported?.invoke()
                }
            })
            PrimaryButton("Cancel", onClick = { pending = null })
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
        if (onImported != null) return@Column

        SectionLabel("Project Phoenix", Modifier.padding(top = 8.dp))
        Text(
            "Switch between the two apps whenever you like. Coming from Project Phoenix: make a backup there and import it here. " +
                "Going there: export here and restore the file in Project Phoenix. Profiles, workouts, routines, 1RMs and " +
                "favourites come along.",
            style = MaterialTheme.typography.bodyMedium
        )
        // The same picker as Import data: the file itself tells which app it's from.
        if (toImport == null && fromPhoenix == null) {
            PrimaryButton("Import from Project Phoenix", enabled = !busy, onClick = { message = null; files.pick() })
        }
        PrimaryButton("Export for Project Phoenix", enabled = !busy, onClick = {
            scope.launch {
                busy = true
                message = runCatching {
                    val today = formatDate(nowMillis(), "yyyy-MM-dd")
                    if (files.save("cable-to-phoenix-$today.json", exportPhoenix(gateway, store, today))) "Exported for Project Phoenix." else null
                }.getOrElse { "Export failed." }
                busy = false
            }
        })

        SectionLabel("Workouts", Modifier.padding(top = 8.dp))
        if (!confirmDelete) {
            PrimaryButton("Delete all workouts", onClick = { confirmDelete = true; message = null })
        } else {
            Text("Delete every workout${if (synced) ", also on your other devices" else ""}? Profiles, 1RMs and routines stay.", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            PrimaryButton("Yes, delete them", accent = true, onClick = {
                gateway.deleteAllWorkouts()
                confirmDelete = false
                message = "All workouts deleted."
            })
            PrimaryButton("Cancel", onClick = { confirmDelete = false })
        }
        extras?.invoke()
    }
}

/** Everything in one file, through the system's save dialog. False when it was cancelled. */
internal suspend fun exportPersonalData(gateway: TrainerGateway, store: CleanUiStore, files: DataFiles): Boolean {
    val now = nowMillis()
    val text = PersonalData.encode(store.snapshot(), gateway.dataPlatform, gateway.exportData(), now, gateway.history.first())
    return files.save("cable-data-${formatDate(now, "yyyy-MM-dd")}.json", text)
}

private fun count(n: Int, what: String) = if (n == 1) "1 $what" else "$n ${what}s"

private suspend fun importPhoenix(gateway: TrainerGateway, store: CleanUiStore, file: PhoenixData.File): String {
    val here = gateway.lifters.first()
    // One person on both sides is the same person, also when the profile there is just called "Default".
    val ids = if (here.size == 1 && file.lifters.size == 1) mapOf(file.lifters.single().id to here.single().id)
    else matchLifters(gateway, file.lifters)
    val workoutsOk = file.workouts.isEmpty() || gateway.importWorkouts(PhoenixData.workoutsFor(file, ids))
    val local = store.routines.first()
    val routines = PhoenixData.routinesFor(file, ids, local)
    if (routines.isNotEmpty()) store.saveRoutines(local + routines)
    // A 1RM that's already here stays.
    val known = store.storedOneRepMaxes.first()
    file.oneRepMaxes.forEach { (from, all) ->
        val lifter = ids[from] ?: return@forEach
        all.filterKeys { it !in known[lifter].orEmpty() }.forEach { (exercise, kg) ->
            store.saveOneRepMax(lifter, exercise, OneRepMax(kg, OneRepMaxSource.MANUAL, nowMillis()))
        }
    }
    gateway.exercises.first().filter { it.id in file.favorites && !it.isFavorite }.forEach { gateway.toggleFavorite(it.id) }
    return when {
        !workoutsOk -> "Routines and 1RMs imported, but the workouts couldn't be saved."
        file.unknownExercises.isEmpty() -> "Project Phoenix data imported."
        else -> "Project Phoenix data imported. Not in Cable, so left out of the routines: ${file.unknownExercises.joinToString(", ")}."
    }
}

private suspend fun exportPhoenix(gateway: TrainerGateway, store: CleanUiStore, today: String): String {
    val lifters = gateway.lifters.first()
    val tested = store.storedOneRepMaxes.first()
    val own = store.exerciseOneRepMaxes.first()
    return PhoenixData.encode(
        lifters = lifters,
        workouts = gateway.history.first(),
        routines = store.routines.first(),
        oneRepMaxes = lifters.associate { l -> l.id to (tested[l.id].orEmpty().mapValues { it.value.kg } + own[l.id].orEmpty()) },
        exercises = gateway.exercises.first { it.isNotEmpty() },
        restSeconds = store.defaultRest.first(),
        now = nowMillis(),
        today = today,
        loadKg = { lifter, exercise, percent ->
            // The same order as the rest of the app: set in a workout, tested, else scaled from a tested lift.
            val kg = own[lifter]?.get(exercise) ?: tested[lifter]?.get(exercise)?.kg
                ?: store.oneRepMaxMap.estimate(exercise, tested[lifter].orEmpty())
            kg?.let { LoadCalculator.loadForPercent(it, percent) }?.takeIf { it > 0f }
        }
    )
}

/** File profile id -> the profile here with the same name, which is added first when there's none. */
private suspend fun matchLifters(gateway: TrainerGateway, fileLifters: List<PersonalData.FileLifter>): Map<String, String> {
    fun key(name: String) = name.trim().lowercase()
    val ids = mutableMapOf<String, String>()
    for (lifter in fileLifters) {
        val here = gateway.lifters.first().firstOrNull { key(it.name) == key(lifter.name) && it.id !in ids.values }
        if (here != null) { ids[lifter.id] = here.id; continue }
        val before = gateway.lifters.first().map { it.id }.toSet()
        gateway.addLifter(lifter.name.trim(), lifter.color)
        val added = withTimeoutOrNull(5_000) {
            gateway.lifters.first { list -> list.any { it.id !in before && key(it.name) == key(lifter.name) } }
        }?.firstOrNull { it.id !in before && key(it.name) == key(lifter.name) }
        if (added != null) ids[lifter.id] = added.id
    }
    return ids
}
