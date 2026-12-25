package nl.nielsnotsmurf.cleanui.sync

import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import nl.nielsnotsmurf.cleanui.platform.nowMillis

/** One record on the server; [data] is null when it was deleted. */
internal class SyncRecord(val kind: String, val id: String, val data: JsonElement?, val updatedAt: Long) {
    val key: String get() = "$kind:$id"
}

internal class SyncPage(val records: List<SyncRecord>, val cursor: Long)

/** The server said no ([code], for example "unauthorized"), or couldn't be reached ("offline"). */
class SyncException(val code: String) : Exception(code)

class HttpReply(val status: Int, val body: String)

/** Sends one HTTP request; throws when there is no connection. */
fun interface HttpSender {
    suspend fun send(method: String, url: String, token: String?, body: String?): HttpReply
}

/** The Cable sync server (sync-backend/ in the repository). */
internal class SyncApi(private val http: HttpSender, private val baseUrl: String = SYNC_URL) {

    suspend fun requestCode(email: String) {
        call("POST", "/auth/request", null, buildJsonObject {
            put("email", email)
            put("pow", proofOfWork(email, nowMillis()))
        })
    }

    /** The session for the code from the e-mail. */
    suspend fun verify(email: String, code: String): Session =
        call("POST", "/auth/verify", null, buildJsonObject { put("email", email); put("code", code) })
            .let { Session(it.getValue("token").jsonPrimitive.content, it.getValue("user").jsonPrimitive.content) }

    class Session(val token: String, val user: String)

    suspend fun logout(token: String) { call("POST", "/auth/logout", token, JsonObject(emptyMap())) }

    suspend fun deleteAccount(token: String) { call("DELETE", "/account", token, null) }

    suspend fun pull(token: String, since: Long): SyncPage {
        val o = call("GET", "/sync/pull?since=$since", token, null)
        return SyncPage(
            records = o.getValue("records").jsonArray.map { e ->
                val r = e.jsonObject
                val deleted = r.getValue("deleted").jsonPrimitive.int == 1
                SyncRecord(
                    r.getValue("kind").jsonPrimitive.content,
                    r.getValue("id").jsonPrimitive.content,
                    r["data"]?.jsonPrimitive?.contentOrNull?.takeUnless { deleted }?.let { Json.parseToJsonElement(it) },
                    r.getValue("updated_at").jsonPrimitive.long
                )
            },
            cursor = o.getValue("cursor").jsonPrimitive.long
        )
    }

    suspend fun push(token: String, records: List<SyncRecord>) {
        call("POST", "/sync/push", token, buildJsonObject {
            put("records", JsonArray(records.map { r ->
                buildJsonObject {
                    put("kind", r.kind)
                    put("id", r.id)
                    put("data", r.data ?: JsonNull)
                    put("updatedAt", r.updatedAt)
                    put("deleted", r.data == null)
                }
            }))
        })
    }

    private suspend fun call(method: String, path: String, token: String?, body: JsonObject?): JsonObject {
        val reply = try {
            http.send(method, baseUrl + path, token, body?.toString())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw SyncException("offline")
        }
        val json = runCatching { Json.parseToJsonElement(reply.body).jsonObject }.getOrNull()
        if (reply.status !in 200..299 || json == null) {
            throw SyncException(json?.get("error")?.jsonPrimitive?.contentOrNull ?: "server_error")
        }
        return json
    }

    companion object {
        const val SYNC_URL = "https://cable-sync.nielsscholtes91.workers.dev"
        const val POW_BITS = 16

        /**
         * The bot check: a nonce for which sha256("email:time:nonce") starts with [POW_BITS] zero bits.
         * It takes a moment for one person and makes requesting codes in bulk expensive.
         */
        suspend fun proofOfWork(email: String, time: Long): JsonObject {
            var nonce = 0L
            while (true) {
                val h = sha256("$email:$time:$nonce".encodeToByteArray())
                val head = (h[0].toInt() and 0xff shl 24) or (h[1].toInt() and 0xff shl 16) or (h[2].toInt() and 0xff shl 8) or (h[3].toInt() and 0xff)
                if (head ushr (32 - POW_BITS) == 0) return buildJsonObject { put("t", JsonPrimitive(time)); put("n", JsonPrimitive(nonce)) }
                nonce++
                // Lets the screen draw: the browser has one thread.
                if (nonce % 2000 == 0L) yield()
            }
        }
    }
}
