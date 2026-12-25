package nl.nielsnotsmurf.cleanui.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.await
import nl.nielsnotsmurf.cleanui.data.CleanUiStore
import nl.nielsnotsmurf.cleanui.gateway.TrainerGateway
import nl.nielsnotsmurf.cleanui.platform.Pbkdf2

internal actual fun sha256(bytes: ByteArray): ByteArray = Pbkdf2.sha256(bytes)

private const val STORAGE_KEY = "cable_sync"

private fun jsRead(key: String): String? = js("{ try { return window.localStorage.getItem(key); } catch (e) { return null; } }")

/** False when the browser refuses (full or blocked). */
private fun jsWrite(key: String, value: String?): Boolean = js("""{
    try { if (value == null) window.localStorage.removeItem(key); else window.localStorage.setItem(key, value); return true; }
    catch (e) { return false; }
}""")

private object BrowserSyncStorage : SyncStorage {
    override suspend fun read(): String? = jsRead(STORAGE_KEY)
    override suspend fun write(text: String?) {
        if (!jsWrite(STORAGE_KEY, text)) error("Couldn't save the sync state")
    }
}

/** "status newline body". */
private fun jsSend(method: String, url: String, token: String?, body: String?): kotlin.js.Promise<JsString> = js("""{
    const headers = {};
    if (token != null) headers['Authorization'] = 'Bearer ' + token;
    if (body != null) headers['Content-Type'] = 'application/json';
    return fetch(url, { method: method, headers: headers, body: body == null ? undefined : body, credentials: 'omit', cache: 'no-store' })
        .then(r => r.text().then(t => r.status + '\n' + t));
}""")

private val browserHttp = HttpSender { method, url, token, body ->
    val text = jsSend(method, url, token, body).await<JsString>().toString()
    HttpReply(text.substringBefore('\n').toInt(), text.substringAfter('\n'))
}

@Composable
actual fun rememberCloudSync(store: CleanUiStore, gateway: TrainerGateway): CloudSync =
    remember(store, gateway) { CloudSync(store, gateway, BrowserSyncStorage, browserHttp) }
