package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.model.BiosEntity
import com.example.model.GameEntity
import com.example.model.DownloadedGameSaveEntity
import com.example.model.MemoryCardEntity
import com.example.model.SaveStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY isBuiltInTest ASC, lastPlayedMillis DESC, title ASC")
    fun observeAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getById(id: Long): GameEntity?

    @Query("SELECT * FROM games WHERE uriString = :uri LIMIT 1")
    suspend fun findByUri(uri: String): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGame(game: GameEntity): Long

    @Update
    suspend fun updateGame(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGameById(id: Long)

    @Query("SELECT COUNT(*) FROM games")
    suspend fun countGames(): Int
}

@Dao
interface BiosDao {
    @Query("SELECT * FROM bios_files ORDER BY isActive DESC, addedMillis DESC")
    fun observeAllBios(): Flow<List<BiosEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBios(bios: BiosEntity): Long

    @Query("UPDATE bios_files SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END")
    suspend fun setActiveBios(activeId: Long)

    @Query("DELETE FROM bios_files WHERE id = :id")
    suspend fun deleteBiosById(id: Long)
}

@Dao
interface SaveStateDao {
    @Query("SELECT * FROM save_states WHERE gameId = :gameId ORDER BY slotIndex ASC")
    fun observeStatesForGame(gameId: Long): Flow<List<SaveStateEntity>>

    @Query("SELECT * FROM save_states WHERE gameId = :gameId AND slotIndex = :slotIndex LIMIT 1")
    suspend fun getSlot(gameId: Long, slotIndex: Int): SaveStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaveState(state: SaveStateEntity): Long

    @Query("DELETE FROM save_states WHERE id = :id")
    suspend fun deleteStateById(id: Long)
}

@Dao
interface DownloadedGameSaveDao {
    @Query("SELECT * FROM downloaded_game_saves ORDER BY gameSerial ASC, importedAtMillis DESC")
    fun observeAll(): Flow<List<DownloadedGameSaveEntity>>

    @Query("SELECT * FROM downloaded_game_saves WHERE gameSerial = :serial ORDER BY importedAtMillis DESC")
    fun observeForGame(serial: String): Flow<List<DownloadedGameSaveEntity>>

    @Query("SELECT * FROM downloaded_game_saves WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): DownloadedGameSaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(save: DownloadedGameSaveEntity): Long

    @Query("DELETE FROM downloaded_game_saves WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MemoryCardDao {
    @Query("SELECT * FROM memory_cards ORDER BY slotNumber ASC")
    fun observeAllMemoryCards(): Flow<List<MemoryCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryCard(card: MemoryCardEntity): Long

    @Update
    suspend fun updateMemoryCard(card: MemoryCardEntity)

    @Query("SELECT COUNT(*) FROM memory_cards")
    suspend fun countCards(): Int
}

@Database(
    entities = [
        GameEntity::class,
        BiosEntity::class,
        SaveStateEntity::class,
        MemoryCardEntity::class,
        DownloadedGameSaveEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AetherVDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun biosDao(): BiosDao
    abstract fun saveStateDao(): SaveStateDao
    abstract fun memoryCardDao(): MemoryCardDao
    abstract fun downloadedGameSaveDao(): DownloadedGameSaveDao

    companion object {
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS downloaded_game_saves (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, gameId INTEGER, gameSerial TEXT NOT NULL, displayName TEXT NOT NULL, originalFileName TEXT NOT NULL, uriString TEXT NOT NULL, extension TEXT NOT NULL, detectedFormat TEXT NOT NULL, sizeBytes INTEGER NOT NULL, sha256 TEXT NOT NULL, completionLabel TEXT NOT NULL, importedAtMillis INTEGER NOT NULL, isCompatible INTEGER NOT NULL, compatibilityNote TEXT NOT NULL)")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE memory_cards ADD COLUMN imagePath TEXT")
                database.execSQL("ALTER TABLE memory_cards ADD COLUMN imageSizeBytes INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE memory_cards ADD COLUMN imageFormat TEXT NOT NULL DEFAULT 'Belum ada image kartu'")
            }
        }

        @Volatile
        private var INSTANCE: AetherVDatabase? = null

        fun getInstance(context: Context): AetherVDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AetherVDatabase::class.java,
                    "aetherv_emulator.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
        }
    }
}
