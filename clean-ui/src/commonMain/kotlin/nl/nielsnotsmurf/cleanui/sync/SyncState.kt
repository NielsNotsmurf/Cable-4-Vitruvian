package nl.nielsnotsmurf.cleanui.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** What this device last knew of one record. [hash] is null when it's deleted. */
internal data class SyncEntry(val hash: String?, val changedAt: Long, val dirty: Boolean)

/**
 * The sign-in and the sync bookkeeping of this device. Kept apart from CleanUiStore, so the
 * session token never ends up in a data export.
 */
internal class SyncState(
    val email: String,
    /** Empty when signed out: the bookkeeping stays, for signing in to the same account again. */
    val token: String,
    /** The account's id on the server. */
    val user: String,
    /** How far this device has read the server's changes. */
    var cursor: Long = 0,
    /** False until the data that was here before signing in has been merged once. */
    var linked: Boolean = false,
    var lastSyncAt: Long? = null,
    /** Profile id here -> profile id in the cloud. Every device names its own profiles (Android starts with "default"). */
    val profileIds: MutableMap<String, String> = mutableMapOf(),
    /** "kind:id" -> what was last seen. */
    val entries: MutableMap<String, SyncEntry> = mutableMapOf()
) {
    fun signedIn(email: String, token: String) = SyncState(email, token, user, cursor, linked, lastSyncAt, profileIds, entries)

    fun encode(): String = JsonObject(
        buildMap {
            put("email", JsonPrimitive(email))
            put("token", JsonPrimitive(token))
            put("user", JsonPrimitive(user))
            put("cursor", JsonPrimitive(cursor))
            put("linked", JsonPrimitive(linked))
            put("lastSyncAt", JsonPrimitive(lastSyncAt))
            put("profiles", JsonObject(profileIds.mapValues { JsonPrimitive(it.value) }))
            put("entries", JsonObject(this@SyncState.entries.mapValues { (_, e) ->
                JsonArray(listOf(JsonPrimitive(e.hash), JsonPrimitive(e.changedAt), JsonPrimitive(if (e.dirty) 1 else 0)))
            }))
        }
    ).toString()

    companion object {
        fun decode(text: String?): SyncState? = runCatching {
            val o = Json.parseToJsonElement(text ?: return null).jsonObject
            SyncState(
                email = o.getValue("email").jsonPrimitive.content,
                token = o.getValue("token").jsonPrimitive.content,
                user = o.getValue("user").jsonPrimitive.content,
                cursor = o.getValue("cursor").jsonPrimitive.long,
                linked = o.getValue("linked").jsonPrimitive.boolean,
                lastSyncAt = o["lastSyncAt"]?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
                profileIds = o.getValue("profiles").jsonObject.mapValuesTo(mutableMapOf()) { it.value.jsonPrimitive.content },
                entries = o.getValue("entries").jsonObject.mapValuesTo(mutableMapOf()) { (_, v) ->
                    val e = v.jsonArray
                    SyncEntry(e[0].jsonPrimitive.contentOrNull, e[1].jsonPrimitive.long, e[2].jsonPrimitive.int == 1)
                }
            )
        }.getOrNull()
    }
}
