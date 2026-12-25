package nl.nielsnotsmurf.cleanui.sync

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal actual fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

/** App-private and left out of Android's cloud backup, so the session never leaves this phone. */
private class FileSyncStorage(context: Context) : SyncStorage {
    private val file = File(context.noBackupFilesDir, "cable_sync.json")

    override suspend fun read(): String? = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }

    override suspend fun write(text: String?) = withContext(Dispatchers.IO) {
        if (text == null) { file.delete(); return@withContext }
        // Written next to it first: a crash halfway must not cut the file short.
        val next = File(file.path + ".tmp")
        next.writeText(text)
        if (!next.renameTo(file)) throw java.io.IOException("Couldn't save the sync state")
    }
}

private val androidHttp = HttpSender { method, url, token, body ->
    withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = false
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                val bytes = body.toByteArray()
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            val status = c.responseCode
            HttpReply(status, (if (status < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            c.disconnect()
        }
    }
}

@Composable
actual fun rememberCloudSync(store: CleanUiStore, gateway: TrainerGateway): CloudSync {
    val context = LocalContext.current.applicationContext
    return remember(store, gateway) { CloudSync(store, gateway, FileSyncStorage(context), androidHttp) }
}
