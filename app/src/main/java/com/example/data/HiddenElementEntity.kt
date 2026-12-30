package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Persisted CSS selector hidden by the user via "Hide Distracting Items" on a specific host.
 */
@Entity(
    tableName = "hidden_elements",
    indices = [Index(value = ["host"])],
)
data class HiddenElementEntity(
    @PrimaryKey val id: String,
    val host: String,
    val selector: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface HiddenElementDao {
    @Query("SELECT * FROM hidden_elements WHERE host = :host ORDER BY createdAt ASC")
    suspend fun getForHost(host: String): List<HiddenElementEntity>

    @Query("SELECT * FROM hidden_elements ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<HiddenElementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(element: HiddenElementEntity)

    @Query("DELETE FROM hidden_elements WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM hidden_elements WHERE host = :host AND selector = :selector")
    suspend fun deleteByHostAndSelector(host: String, selector: String)

    @Query("DELETE FROM hidden_elements WHERE host = :host")
    suspend fun clearForHost(host: String)

    @Query("DELETE FROM hidden_elements")
    suspend fun clearAll()
}
