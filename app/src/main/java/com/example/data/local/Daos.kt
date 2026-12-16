package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CommandAliasDao {
    @Query("SELECT * FROM command_aliases ORDER BY actionType ASC, isBuiltIn DESC, phrase ASC")
    fun observeAll(): Flow<List<CommandAliasEntity>>

    @Query("SELECT * FROM command_aliases")
    suspend fun getAll(): List<CommandAliasEntity>

    @Query("SELECT COUNT(*) FROM command_aliases")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alias: CommandAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(aliases: List<CommandAliasEntity>)

    @Update
    suspend fun update(alias: CommandAliasEntity)

    @Query("DELETE FROM command_aliases WHERE id = :id")
    suspend fun deleteById(id: Int)
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CommandHistoryEntity): Long

    @Query("DELETE FROM command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM command_history")
    suspend fun deleteAll()
}
