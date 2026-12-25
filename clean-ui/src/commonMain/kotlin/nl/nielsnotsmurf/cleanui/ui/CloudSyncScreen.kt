package nl.nielsnotsmurf.cleanui.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.nielsnotsmurf.cleanui.platform.formatDate
import nl.nielsnotsmurf.cleanui.sync.CloudSync
import nl.nielsnotsmurf.cleanui.theme.CleanColors
import nl.nielsnotsmurf.cleanui.ui.components.PrimaryButton
import nl.nielsnotsmurf.cleanui.ui.components.SectionLabel

/** Settings, Sync between devices: sign in with a code by e-mail, see the state, sign out or delete the account. */
@Composable
fun CloudSyncScreen(cloud: CloudSync) {
    val status by cloud.status.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (status.email == null) SignIn(cloud, status.problem) else SignedIn(cloud)
    }
}

@Composable
private fun SignIn(cloud: CloudSync, problem: String?) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember(problem) { mutableStateOf(problem) }

    fun run(action: suspend () -> String?, done: () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            error = action()
            busy = false
            if (error == null) done()
        }
    }
    fun send() = run({ cloud.requestCode(email) }) { sent = true; code = "" }
    fun signIn() = run({ cloud.signIn(email, code) }) {}

    Text(
        "Use Cable on several devices with the same profiles, workouts, 1RMs and routines. It's free and optional: " +
            "without it everything stays on this device only.",
        style = MaterialTheme.typography.bodyMedium
    )
    if (!sent) {
        Field(email, { email = it.take(254) }, "E-mail address", KeyboardType.Email, enabled = !busy, onDone = ::send)
        PrimaryButton("E-mail me a code", accent = true, enabled = email.contains('@'), loading = busy, onClick = ::send)
    } else {
        Text("Type the 6-digit code we sent to ${email.trim()}. Not there? Look in your spam folder.", style = MaterialTheme.typography.bodyLarge)
        // Longer than 6: the code for app store reviewers.
        Field(code, { code = it.filter(Char::isDigit).take(12) }, "Code", KeyboardType.Number, enabled = !busy, onDone = ::signIn)
        PrimaryButton("Sign in", accent = true, enabled = code.length >= 6, loading = busy, onClick = ::signIn)
        TextButton(onClick = { sent = false; error = null }, enabled = !busy) { Text("Send a new code or change the address", color = CleanColors.Ink) }
    }
    error?.let { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }

    SectionLabel("Good to know", Modifier.padding(top = 8.dp))
    Text(
        "When you sign in, your e-mail address, profiles, workouts (with average heart rate), 1RMs and routines are stored on " +
            "Cable's server at Cloudflare. PINs and settings stay on this device, and a PIN doesn't lock the synced copy. " +
            "Everyone's profile on this device syncs along. You can delete the account and its data here at any time.",
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun SignedIn(cloud: CloudSync) {
    val status by cloud.status.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text(status.email.orEmpty(), style = MaterialTheme.typography.titleLarge)
    val last = status.lastSyncAt
    Text(
        when {
            status.syncing && last == null -> "Syncing for the first time…"
            status.problem != null -> status.problem.orEmpty()
            last != null -> "Last synced ${formatDate(last, "d MMM, HH:mm")}. Changes sync by themselves while Cable is open."
            else -> "Not synced yet."
        },
        style = MaterialTheme.typography.bodyMedium
    )
    PrimaryButton("Sync now", accent = true, loading = status.syncing, onClick = cloud::syncNow)

    SectionLabel("Account", Modifier.padding(top = 8.dp))
    if (!confirmDelete) {
        PrimaryButton("Sign out", enabled = !busy, onClick = { scope.launch { busy = true; cloud.signOut(); busy = false } })
        Text("Your data stays on this device; it only stops syncing.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { confirmDelete = true; error = null }) { Text("Delete account", color = CleanColors.Ink) }
    } else {
        Text(
            "Delete your account and everything stored on the server? This can't be undone. Your devices keep what they have.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        PrimaryButton("Yes, delete my account", accent = true, loading = busy, onClick = {
            scope.launch { busy = true; error = cloud.deleteAccount(); busy = false }
        })
        PrimaryButton("Cancel", enabled = !busy, onClick = { confirmDelete = false })
    }
    error?.let { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    enabled: Boolean,
    onDone: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CleanColors.Ink, focusedLabelColor = CleanColors.Ink),
        modifier = Modifier.fillMaxWidth()
    )
}
