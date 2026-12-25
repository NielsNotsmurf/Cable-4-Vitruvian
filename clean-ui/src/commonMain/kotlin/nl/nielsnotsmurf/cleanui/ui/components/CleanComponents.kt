package nl.nielsnotsmurf.cleanui.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import nl.nielsnotsmurf.cleanui.logic.LoadCalculator
import nl.nielsnotsmurf.cleanui.model.ExerciseCard
import nl.nielsnotsmurf.cleanui.model.OneRepMax
import nl.nielsnotsmurf.cleanui.model.TrainerConnection
import nl.nielsnotsmurf.cleanui.model.WeightUnit
import nl.nielsnotsmurf.cleanui.theme.CleanColors
import nl.nielsnotsmurf.cleanui.ui.UiLifter

/** Light press feedback: the element springs to 96% while a finger is down. Pair with [clickable] on the same [source]. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) 0.96f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** A round (i) that keeps an explanation off the screen until someone asks for it. */
@Composable
fun InfoButton(title: String, text: String, modifier: Modifier = Modifier, tint: Color = CleanColors.Muted) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier) {
        Icon(Icons.Outlined.Info, contentDescription = "Explain: $title", tint = tint, modifier = Modifier.size(22.dp))
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Got it", color = CleanColors.Ink) } }
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = CleanColors.Muted,
        modifier = modifier
    )
}

@Composable
fun Dot(color: Color, size: Int = 9) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

@Composable
fun LifterChip(lifter: UiLifter, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) CleanColors.Ink else Color.Transparent)
            .border(1.dp, if (selected) CleanColors.Ink else CleanColors.Line, shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Dot(lifter.color)
        Text(
            lifter.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else CleanColors.Ink
        )
    }
}

@Composable
fun CleanFilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (selected) CleanColors.Ink else Color.Transparent, label = "chipFill")
    val edge by animateColorAsState(if (selected) CleanColors.Ink else CleanColors.Line, label = "chipEdge")
    val label by animateColorAsState(if (selected) Color.White else CleanColors.Ink, label = "chipLabel")
    Box(
        modifier = Modifier
            .pressScale(source)
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = label)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val bg by animateColorAsState(
        when {
            !enabled -> CleanColors.Line
            accent -> CleanColors.Accent
            else -> CleanColors.Ink
        },
        label = "buttonFill"
    )
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(source, enabled && !loading)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled && !loading, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) Color.White else CleanColors.Muted)
        }
    }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(source)
            .heightIn(min = 52.dp)
            .clip(shape)
            .border(1.5.dp, CleanColors.Line, shape)
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Cables an exercise pulls on. Every load in the app is per cable; this says how many carry it. */
fun cablesOf(cableConfig: String?): Int = if (cableConfig == "SINGLE") 1 else 2

val ExerciseCard.cables: Int get() = cablesOf(cableConfig)

/**
 * Small cable mark next to a load: one or two cables, each a line with a handle. Every load
 * shown is per cable, so two cables means the trainer pulls that load on each side.
 */
@Composable
fun CableIcon(cables: Int, color: Color = CleanColors.Muted, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = if (cables == 2) 14.dp else 8.dp, height = 16.dp)) {
        val w = 2.dp.toPx()
        val r = 2.5.dp.toPx()
        val xs = if (cables == 2) listOf(size.width * 0.25f, size.width * 0.75f) else listOf(size.width / 2)
        xs.forEach { x ->
            drawLine(color, Offset(x, 0f), Offset(x, size.height - 2 * r), strokeWidth = w, cap = StrokeCap.Round)
            drawCircle(color, r, Offset(x, size.height - r))
        }
    }
}

/** A load with its cable mark, e.g. "50 kg ‖" for 50 kg on each of two cables. */
@Composable
fun LoadText(
    text: String,
    cables: Int,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = CleanColors.Ink,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = style, color = color, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        CableIcon(cables, color = color.copy(alpha = 0.7f))
    }
}

/**
 * Shown while a set is waiting to start: after a few seconds without a connected trainer it
 * says that's why nothing happens yet, instead of an endless spinner.
 */
@Composable
fun TrainerSearchHint(connection: TrainerConnection, waiting: Boolean, modifier: Modifier = Modifier) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(waiting) {
        slow = false
        if (waiting) { delay(4000); slow = true }
    }
    if (!waiting || !slow || connection is TrainerConnection.Connected) return
    val text = when (connection) {
        is TrainerConnection.Failed -> "Couldn't connect to your Vitruvian: ${connection.message}"
        else -> "No Vitruvian found yet. The set starts once the trainer is connected. Check it's switched on and nearby."
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = CleanColors.Danger,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth()
    )
}

/** Square-ish shortcut on the Train screen. */
@Composable
fun Tile(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressScale(source)
            .heightIn(min = 96.dp)
            .clip(shape)
            .border(1.5.dp, CleanColors.Line, shape)
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CleanColors.Muted)
    }
}

/**
 * A − value + control. The value never wraps over two lines: it shrinks to fit. With [onTyped],
 * tapping the value opens a field to type it ([typedSuffix] is shown behind it, e.g. "kg").
 */
@Composable
fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    onTyped: ((Float) -> Unit)? = null,
    typedSuffix: String = ""
) {
    var typing by remember { mutableStateOf(false) }
    if (typing && onTyped != null) {
        val start = value.substringBefore(' ').filter { it.isDigit() || it == '.' || it == ',' }
        var text by remember { mutableStateOf(start) }
        val entered = text.replace(',', '.').toFloatOrNull()?.takeIf { it > 0f }
        AlertDialog(
            onDismissRequest = { typing = false },
            containerColor = CleanColors.Background,
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                    singleLine = true,
                    suffix = { if (typedSuffix.isNotEmpty()) Text(typedSuffix) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(enabled = entered != null, onClick = { onTyped(entered!!); typing = false }) {
                    Text("Set", color = CleanColors.Ink)
                }
            },
            dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel", color = CleanColors.Ink) } }
        )
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(label)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Narrow rows (two steppers side by side in a dialog) get smaller keys, leaving room for the value.
        val key = if (maxWidth < 170.dp) 36.dp else 48.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CleanColors.Surface)
                .padding(if (key < 48.dp) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepperKey("−", onMinus, key)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .then(if (onTyped != null) Modifier.clickable(role = Role.Button) { typing = true } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                // Shrink long values ("10", "102.5 lb") so they stay on one line in narrow rows.
                val base = MaterialTheme.typography.headlineMedium
                val fits = with(LocalDensity.current) { maxWidth.toPx() / (base.fontSize.toPx() * 0.62f) }
                val style = if (value.length <= fits) base else base.copy(fontSize = base.fontSize * (fits / value.length).coerceIn(0.5f, 1f))
                Text(
                    value,
                    textAlign = TextAlign.Center,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                    textDecoration = if (onTyped != null) TextDecoration.Underline else null
                )
            }
            StepperKey("+", onPlus, key)
        }
        }
    }
}

@Composable
private fun StepperKey(symbol: String, onClick: () -> Unit, size: Dp = 48.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ConnectionPill(
    connection: TrainerConnection,
    onDisconnect: (() -> Unit)? = null,
    onConnect: (() -> Unit)? = null,
    /** Offered next to Connect: train on a simulated trainer, e.g. to try a workout without a Vitruvian. */
    onSimulate: (() -> Unit)? = null
) {
    val canSimulate = onSimulate != null && (connection is TrainerConnection.Disconnected || connection is TrainerConnection.Failed)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StatusPill(connection, onDisconnect, onConnect)
        if (canSimulate) {
            Text(
                "Simulate",
                style = MaterialTheme.typography.labelMedium,
                color = CleanColors.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, CleanColors.Line, RoundedCornerShape(50))
                    .clickable(role = Role.Button) { onSimulate?.invoke() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun StatusPill(connection: TrainerConnection, onDisconnect: (() -> Unit)?, onConnect: (() -> Unit)?) {
    val (color, text) = when (connection) {
        is TrainerConnection.Connected -> CleanColors.Success to connection.deviceName
        TrainerConnection.Connecting -> CleanColors.Accent to "Connecting"
        is TrainerConnection.Failed -> CleanColors.Danger to "Not connected"
        TrainerConnection.Disconnected -> CleanColors.Muted to "Not connected"
    }
    val canDisconnect = onDisconnect != null && connection is TrainerConnection.Connected
    // Not connected (also after the link dropped mid-workout): tap to connect again.
    val canConnect = onConnect != null && (connection is TrainerConnection.Disconnected || connection is TrainerConnection.Failed)
    var asking by remember { mutableStateOf(false) }
    if (asking && canDisconnect) {
        AlertDialog(
            onDismissRequest = { asking = false },
            containerColor = CleanColors.Background,
            title = { Text("Disconnect ${(connection as TrainerConnection.Connected).deviceName}?") },
            text = { Text("The trainer is free again for another phone or browser. Starting a set connects it again.") },
            confirmButton = {
                TextButton(onClick = { asking = false; onDisconnect?.invoke() }) { Text("Disconnect", color = CleanColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } }
        )
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, CleanColors.Line, RoundedCornerShape(50))
            .then(
                when {
                    canDisconnect -> Modifier.clickable(role = Role.Button) { asking = true }
                    canConnect -> Modifier.clickable(role = Role.Button) { onConnect?.invoke() }
                    else -> Modifier
                }
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Dot(color, 8)
        Text(text, style = MaterialTheme.typography.labelMedium)
        if (canDisconnect) Text("· Disconnect", style = MaterialTheme.typography.labelMedium, color = CleanColors.Muted)
        if (canConnect) Text("· Connect", style = MaterialTheme.typography.labelMedium, color = CleanColors.Accent)
    }
}

/** Small orange tag, used for "Benchmark" when a lifter has no 1RM. */
@Composable
fun Tag(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = CleanColors.AccentInk,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CleanColors.AccentSoft)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** One line per active lifter: their 1RM in their colour, "~" for related estimates. */
@Composable
fun OneRepMaxColumn(
    lifters: List<UiLifter>,
    oneRepMaxFor: (String) -> OneRepMax?,
    unit: WeightUnit,
    cables: Int
) {
    val missing = lifters.filter { oneRepMaxFor(it.id) == null }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lifters.forEach { l ->
            val orm = oneRepMaxFor(l.id) ?: return@forEach
            LoadText((if (orm.isEstimate) "~" else "") + LoadCalculator.format(orm.kg, unit), cables, color = l.color)
        }
        when {
            missing.isEmpty() -> Unit
            missing.size == lifters.size -> Tag("Benchmark")
            else -> Tag(missing.joinToString { it.name } + ": test")
        }
    }
}

@Composable
fun ExerciseRow(
    exercise: ExerciseCard,
    subtitle: String,
    lifters: List<UiLifter>,
    oneRepMaxFor: (String) -> OneRepMax?,
    unit: WeightUnit,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CleanColors.Surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    exercise.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = CleanColors.Muted
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            OneRepMaxColumn(lifters, oneRepMaxFor, unit, exercise.cables)
            trailing?.invoke()
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(CleanColors.Line))
    }
}
