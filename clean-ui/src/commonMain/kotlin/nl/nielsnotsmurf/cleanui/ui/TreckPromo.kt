package nl.nielsnotsmurf.cleanui.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.nielsnotsmurf.cleanui.data.rememberCleanUiStore

/** The author's other app, Treck (kcal tracking). A small notice the user can dismiss for good. */
const val TRECK_URL = "https://treckapp.com"

@Composable
fun TreckPromo() {
    val store = rememberCleanUiStore()
    val dismissed by store.treckPromoDismissed.collectAsState(true)
    var hidden by remember { mutableStateOf(false) }
    if (dismissed || hidden) return
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { uriHandler.openUri(TRECK_URL) }
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Try my other app Treck for kcal tracking, with a free subscription",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = {
            hidden = true
            scope.launch { store.dismissTreckPromo() }
        }) { Text("Hide", style = MaterialTheme.typography.bodySmall) }
    }
}
