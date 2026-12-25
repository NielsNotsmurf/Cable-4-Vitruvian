package nl.nielsnotsmurf.cleanui.sync

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One round of sync. The device's own storage stays the source of truth: the engine compares it
 * with what it last saw to find changes (so no screen has to report them), takes in newer records
 * from the cloud, and sends its own. For the same record the last change wins.
 */
internal class SyncEngine(
    private val api: SyncApi,
    private val data: SyncData,
    private val now: () -> Long,
    private val save: suspend (SyncState) -> Unit
) {
    suspend fun sync(state: SyncState) {
        if (state.linked) {
            // Before going online, so changes made offline keep the time they were made.
            noteChanges(state)
            save(state)
        }

        val incoming = LinkedHashMap<String, SyncRecord>()
        var cursor = state.cursor
        while (true) {
            val page = api.pull(state.token, cursor)
            page.records.forEach { incoming[it.key] = it }
            if (page.records.isEmpty() || page.cursor <= cursor) break
            cursor = page.cursor
        }

        if (state.linked) noteChanges(state) else link(state, incoming.values)

        val apply = incoming.values.filter { r ->
            val mine = state.entries[r.key]
            mine == null || !mine.dirty && mine.changedAt < r.updatedAt || mine.dirty && mine.changedAt <= r.updatedAt
        }
        if (apply.isNotEmpty()) {
            data.apply(apply, state.profileIds)
            // Compared with what the device really kept: it may store less than the record holds.
            val docs = data.read(state.profileIds)
            apply.forEach { r -> state.entries[r.key] = SyncEntry(docs[r.key]?.hash, r.updatedAt, dirty = false) }
        }
        state.cursor = cursor
        save(state)

        push(state)
        state.lastSyncAt = now()
        save(state)
    }

    /** Marks everything that differs from what was last seen as changed now. */
    private suspend fun noteChanges(state: SyncState) {
        val docs = data.read(state.profileIds)
        docs.forEach { (key, doc) ->
            val seen = state.entries[key]
            if (seen?.hash != doc.hash) state.entries[key] = SyncEntry(doc.hash, after(seen), dirty = true)
        }
        state.entries.entries.filter { it.key !in docs && it.value.hash != null }.map { it.key to it.value }
            .forEach { (key, seen) -> state.entries[key] = SyncEntry(null, after(seen), dirty = true) }
    }

    /** Now, but always later than the version it replaces, also when this device's clock runs behind. */
    private fun after(seen: SyncEntry?): Long = maxOf(now(), (seen?.changedAt ?: 0L) + 1)

    /**
     * The first sync after signing in. Profiles with the same name are the same person. What's here
     * gets an old date where its real one isn't known, so a new phone never overwrites the cloud.
     */
    private suspend fun link(state: SyncState, incoming: Collection<SyncRecord>) {
        val free = incoming.filter { it.kind == SyncData.PROFILE && it.data != null && it.id !in state.profileIds.values }
            .associateTo(mutableMapOf()) { it.id to nameKey(it.data!!.jsonObject["name"]?.jsonPrimitive?.contentOrNull.orEmpty()) }
        data.profiles().filter { it.id !in state.profileIds }.forEach { p ->
            val match = free.entries.firstOrNull { it.value == nameKey(p.name) }?.key ?: return@forEach
            state.profileIds[p.id] = match
            free.remove(match)
        }
        data.read(state.profileIds).forEach { (key, doc) ->
            state.entries[key] = SyncEntry(doc.hash, (doc.madeAt ?: 1L).coerceIn(1L, now()), dirty = true)
        }
        state.linked = true
    }

    private fun nameKey(name: String) = name.trim().lowercase()

    private suspend fun push(state: SyncState) {
        val dirty = state.entries.filterValues { it.dirty }
        if (dirty.isEmpty()) return
        val docs = data.read(state.profileIds)
        dirty.entries.chunked(PUSH_SIZE).forEach { chunk ->
            // A record that changed again since it was noted waits for the next round.
            val current = chunk.filter { (key, e) -> docs[key]?.hash == e.hash }
            api.push(state.token, current.map { (key, e) ->
                SyncRecord(key.substringBefore(':'), key.substringAfter(':'), docs[key]?.data, e.changedAt)
            })
            current.forEach { (key, e) -> state.entries[key] = e.copy(dirty = false) }
            save(state)
        }
    }

    private companion object {
        const val PUSH_SIZE = 200
    }
}
