package com.kianabites.app.data.food

import android.util.Log
import com.kianabites.app.data.local.WaterDao
import com.kianabites.app.data.local.WaterEntryEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Water drunk per day. Saved on the phone first, then pushed to public.water_entries. */
@Singleton
class WaterRepository @Inject constructor(
    private val dao: WaterDao,
    private val supabase: SupabaseClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Mutex()

    fun observeTotal(date: LocalDate): Flow<Int> = dao.observeTotal(date.toString())

    suspend fun add(amountMl: Int, date: LocalDate = LocalDate.now()) {
        require(amountMl > 0)
        dao.upsert(WaterEntryEntity(UUID.randomUUID().toString(), date.toString(), amountMl, System.currentTimeMillis()))
        syncSoon()
    }

    /** Takes back the newest glass of the day. Returns false when there's nothing to undo. */
    suspend fun undoLast(date: LocalDate = LocalDate.now()): Boolean {
        val last = dao.latest(date.toString()) ?: return false
        dao.upsert(last.copy(deleted = true, synced = false, updatedAt = System.currentTimeMillis()))
        syncSoon()
        return true
    }

    fun syncSoon() {
        scope.launch { sync() }
    }

    suspend fun sync(): Result<Unit> = syncLock.withLock {
        runCatching {
            val pending = dao.unsynced()
            if (pending.isEmpty()) return@runCatching
            supabase.from(TABLE).upsert(pending.map { it.toRow() })
            pending.forEach { dao.markSynced(it.id, it.updatedAt) }
        }.onFailure { Log.w(TAG, "Water sync failed", it) }
    }

    /** Brings down a day's water from Supabase, leaving rows with unpushed changes alone. */
    suspend fun pull(date: LocalDate): Result<Unit> = runCatching {
        val remote = supabase.from(TABLE)
            .select { filter { eq("date", date.toString()) } }
            .decodeList<WaterRow>()
        val dirty = dao.unsynced().map { it.id }.toSet()
        val now = System.currentTimeMillis()
        dao.upsertAll(
            remote.filter { it.id !in dirty }
                .map { WaterEntryEntity(it.id, it.date, it.amountMl, now, it.deleted, synced = true) },
        )
    }.onFailure { Log.w(TAG, "Water pull failed", it) }

    suspend fun clearLocal() = dao.clear()

    private companion object {
        const val TABLE = "water_entries"
        const val TAG = "KianaBites"
    }
}

@Serializable
private data class WaterRow(
    val id: String,
    val date: String,
    @SerialName("amount_ml") val amountMl: Int,
    val deleted: Boolean = false,
)

private fun WaterEntryEntity.toRow() = WaterRow(id, date, amountMl, deleted)
