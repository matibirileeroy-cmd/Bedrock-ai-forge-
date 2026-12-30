package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_mods")
data class SavedModEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modId: String,
    val displayName: String,
    val description: String,
    val templateType: String,
    val style: String,
    val primaryColorHex: String,
    val secondaryColorHex: String,
    val accentColorHex: String,
    val speed: Double,
    val health: Int,
    val attackDamage: Int,
    val abilitiesCsv: String,
    val soundsCsv: String,
    val bpHeaderUuid: String,
    val bpModuleUuid: String,
    val rpHeaderUuid: String,
    val rpModuleUuid: String,
    val customModelName: String?,
    val geometryJson: String,
    val deployedToServer: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "server_operators")
data class OperatorEntity(
    @PrimaryKey val gamertag: String,
    val xuid: String,
    val permission: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channel: String, // "mod" or "server"
    val isUser: Boolean,
    val text: String,
    val attachmentLabel: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface SavedModDao {
    @Query("SELECT * FROM saved_mods ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedModEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedModEntity): Long

    @Query("UPDATE saved_mods SET deployedToServer = :deployed WHERE id = :id")
    suspend fun setDeployed(id: Long, deployed: Boolean)

    @Query("DELETE FROM saved_mods WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_mods")
    suspend fun clearAll()
}

@Dao
interface OperatorDao {
    @Query("SELECT * FROM server_operators ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<OperatorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OperatorEntity)

    @Query("DELETE FROM server_operators WHERE LOWER(gamertag) = LOWER(:gamertag)")
    suspend fun deleteByName(gamertag: String)

    @Query("DELETE FROM server_operators")
    suspend fun clearAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE channel = :channel ORDER BY timestamp ASC, id ASC")
    fun observeChannel(channel: String): Flow<List<ChatMessageEntity>>

    @Insert
    suspend fun insert(entity: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE channel = :channel")
    suspend fun clearChannel(channel: String)
}

@Database(
    entities = [SavedModEntity::class, OperatorEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ForgeDatabase : RoomDatabase() {
    abstract fun savedModDao(): SavedModDao
    abstract fun operatorDao(): OperatorDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile private var instance: ForgeDatabase? = null

        fun getInstance(context: Context): ForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ForgeDatabase::class.java,
                    "bedrock_ai_forge.db"
                ).build().also { instance = it }
            }
        }
    }
}
