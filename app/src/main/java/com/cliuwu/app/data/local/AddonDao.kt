package com.cliuwu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class AddonDao {
    @Query("SELECT * FROM addons ORDER BY position ASC")
    abstract fun observeAll(): Flow<List<AddonEntity>>

    @Query("SELECT * FROM addons ORDER BY position ASC")
    abstract suspend fun getAll(): List<AddonEntity>

    @Query("SELECT * FROM addons WHERE baseUrl = :baseUrl LIMIT 1")
    abstract suspend fun getByUrl(baseUrl: String): AddonEntity?

    @Query("SELECT MAX(position) FROM addons")
    abstract suspend fun maxPosition(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(addon: AddonEntity)

    @Transaction
    open suspend fun insertAtEnd(addon: AddonEntity): AddonEntity {
        val positioned = addon.copy(position = (maxPosition() ?: -1) + 1)
        upsert(positioned)
        return positioned
    }

    @Query("DELETE FROM addons WHERE baseUrl = :baseUrl")
    abstract suspend fun deleteByUrl(baseUrl: String)

    @Query("UPDATE addons SET enabled = :enabled WHERE baseUrl = :baseUrl")
    abstract suspend fun setEnabled(baseUrl: String, enabled: Boolean)

    @Query("UPDATE addons SET position = :position WHERE baseUrl = :baseUrl")
    abstract suspend fun updatePosition(baseUrl: String, position: Int)

    @Transaction
    open suspend fun reorder(ordered: List<AddonEntity>) {
        ordered.forEachIndexed { index, row ->
            if (row.position != index) updatePosition(row.baseUrl, index)
        }
    }

    @Transaction
    open suspend fun move(baseUrl: String, delta: Int) {
        val ordered = getAll().sortedBy { it.position }.toMutableList()
        val index = ordered.indexOfFirst { it.baseUrl == baseUrl }
        if (index < 0) return
        val target = (index + delta).coerceIn(0, ordered.lastIndex)
        if (target == index) return
        val item = ordered.removeAt(index)
        ordered.add(target, item)
        reorder(ordered)
    }
}
