package com.example.data

import com.example.model.BiosEntity
import com.example.model.GameEntity
import com.example.model.DownloadedGameSaveEntity
import com.example.model.MemoryCardEntity
import com.example.model.SaveStateEntity
import kotlinx.coroutines.flow.Flow

class AetherVRepository(
    private val database: AetherVDatabase,
    val settingsStore: SettingsDataStore
) {
    private val gameDao = database.gameDao()
    private val biosDao = database.biosDao()
    private val saveStateDao = database.saveStateDao()
    private val memoryCardDao = database.memoryCardDao()
    private val downloadedSaveDao = database.downloadedGameSaveDao()

    val allGames: Flow<List<GameEntity>> = gameDao.observeAllGames()
    val allBios: Flow<List<BiosEntity>> = biosDao.observeAllBios()
    val allMemoryCards: Flow<List<MemoryCardEntity>> = memoryCardDao.observeAllMemoryCards()
    val downloadedGameSaves: Flow<List<DownloadedGameSaveEntity>> = downloadedSaveDao.observeAll()

    suspend fun ensureSeedData() {
        if (memoryCardDao.countCards() == 0) {
            memoryCardDao.insertMemoryCard(
                MemoryCardEntity(
                    slotNumber = 1,
                    name = "AetherV_MC1_Main.ps2",
                    capacityMb = 8,
                    usedKb = 128,
                    totalKb = 8192,
                    isMounted = true
                )
            )
            memoryCardDao.insertMemoryCard(
                MemoryCardEntity(
                    slotNumber = 2,
                    name = "AetherV_MC2_Backup.ps2",
                    capacityMb = 8,
                    usedKb = 0,
                    totalKb = 8192,
                    isMounted = true
                )
            )
        }
        if (gameDao.countGames() == 0) {
            gameDao.insertGame(
                GameEntity(
                    title = "AetherV GPU & Input Benchmark",
                    serial = "AETH-00001",
                    format = "ELF",
                    uriString = "builtin://aetherv-benchmark",
                    sizeBytes = 4_718_592L,
                    region = "Built-in Test",
                    isBuiltInTest = true
                )
            )
        }
    }

    suspend fun upsertGameIfNew(game: GameEntity) {
        val existing = gameDao.findByUri(game.uriString)
        if (existing == null) {
            gameDao.insertGame(game)
        }
    }

    suspend fun updateGame(game: GameEntity) = gameDao.updateGame(game)

    suspend fun deleteGame(id: Long) = gameDao.deleteGameById(id)

    suspend fun markGamePlayed(gameId: Long, addedSeconds: Long) {
        val existing = gameDao.getById(gameId) ?: return
        gameDao.updateGame(
            existing.copy(
                lastPlayedMillis = System.currentTimeMillis(),
                playTimeSeconds = existing.playTimeSeconds + addedSeconds
            )
        )
    }

    suspend fun addBiosAndActivate(bios: BiosEntity) {
        val newId = biosDao.insertBios(bios)
        biosDao.setActiveBios(newId)
    }

    suspend fun activateBios(id: Long) = biosDao.setActiveBios(id)

    suspend fun deleteBios(id: Long) = biosDao.deleteBiosById(id)

    fun observeSaveStates(gameId: Long): Flow<List<SaveStateEntity>> =
        saveStateDao.observeStatesForGame(gameId)

    suspend fun saveStateSlot(
        gameId: Long,
        slotIndex: Int,
        backendUsed: String,
        resolutionScale: Float,
        note: String
    ) {
        val existing = saveStateDao.getSlot(gameId, slotIndex)
        saveStateDao.upsertSaveState(
            SaveStateEntity(
                id = existing?.id ?: 0L,
                gameId = gameId,
                slotIndex = slotIndex,
                label = if (slotIndex == 0) "Auto-Save" else "Slot $slotIndex",
                backendUsed = backendUsed,
                resolutionScale = resolutionScale,
                timestampMillis = System.currentTimeMillis(),
                memoryFootprintMb = (32 * resolutionScale).toInt().coerceAtLeast(32),
                note = note
            )
        )
    }

    suspend fun getSaveStateSlot(gameId: Long, slotIndex: Int): SaveStateEntity? =
        saveStateDao.getSlot(gameId, slotIndex)

    suspend fun deleteSaveState(id: Long) = saveStateDao.deleteStateById(id)

    suspend fun findDownloadedGameSaveByHash(sha256: String): DownloadedGameSaveEntity? =
        downloadedSaveDao.findBySha256(sha256)

    suspend fun addDownloadedGameSave(save: DownloadedGameSaveEntity): Long = downloadedSaveDao.insert(save)

    suspend fun deleteDownloadedGameSave(id: Long) = downloadedSaveDao.deleteById(id)

    fun observeDownloadedSavesForGame(serial: String): Flow<List<DownloadedGameSaveEntity>> =
        downloadedSaveDao.observeForGame(serial)

    suspend fun updateMemoryCardImage(card: MemoryCardEntity) {
        memoryCardDao.updateMemoryCard(card)
    }

    suspend fun formatMemoryCard(card: MemoryCardEntity) {
        memoryCardDao.updateMemoryCard(
            card.copy(usedKb = 64, formattedMillis = System.currentTimeMillis())
        )
    }

    suspend fun toggleMemoryCardMount(card: MemoryCardEntity) {
        memoryCardDao.updateMemoryCard(card.copy(isMounted = !card.isMounted))
    }
}
