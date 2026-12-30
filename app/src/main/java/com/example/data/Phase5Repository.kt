package com.example.data

import com.example.util.CredentialCrypto
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class Phase5Repository(
    private val downloadDao: DownloadDao,
    private val profileDao: ProfileDao,
    private val savedLoginDao: SavedLoginDao,
    private val tabDao: TabDao,
    private val tabGroupDao: TabGroupDao,
    private val bookmarkDao: BookmarkDao,
    private val encryptor: (String) -> String? = CredentialCrypto::encrypt,
    private val decryptor: (String) -> String? = CredentialCrypto::decrypt,
) {
    val downloadsFlow: Flow<List<DownloadEntity>> = downloadDao.observeAll()
    val profilesFlow: Flow<List<BrowserProfileEntity>> = profileDao.observeAll()
    val savedLoginsFlow: Flow<List<SavedLoginEntity>> = savedLoginDao.observeAll()

    // --- Downloads ---

    suspend fun recordDownload(
        systemDownloadId: Long,
        url: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long = 0L,
        status: String = DownloadEntity.STATUS_RUNNING,
    ): DownloadEntity {
        val entity = DownloadEntity(
            id = UUID.randomUUID().toString(),
            systemDownloadId = systemDownloadId,
            url = url,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            status = status,
        )
        downloadDao.upsert(entity)
        return entity
    }

    suspend fun upsertDownload(entity: DownloadEntity) {
        downloadDao.upsert(entity)
    }

    suspend fun getRunningDownloads(): List<DownloadEntity> = downloadDao.getRunning()

    suspend fun updateDownloadStatus(id: String, status: String, sizeBytes: Long, localUri: String) {
        downloadDao.updateStatus(id, status, sizeBytes, localUri)
    }

    suspend fun deleteDownload(id: String) {
        downloadDao.deleteById(id)
    }

    suspend fun clearDownloads() {
        downloadDao.clearAll()
    }

    // --- Profiles ---

    suspend fun ensureDefaultProfileExists() {
        if (profileDao.getById(BrowserProfileEntity.DEFAULT_PROFILE_ID) == null) {
            profileDao.upsert(
                BrowserProfileEntity(
                    id = BrowserProfileEntity.DEFAULT_PROFILE_ID,
                    name = BrowserProfileEntity.DEFAULT_PROFILE_NAME,
                    colorKey = "blue",
                    searchEngineId = SearchEngine.GOOGLE.id,
                    isDefault = true,
                    createdAt = 0L,
                ),
            )
        }
    }

    suspend fun createProfile(
        name: String,
        colorKey: String,
        searchEngine: SearchEngine,
    ): BrowserProfileEntity? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val profile = BrowserProfileEntity(
            id = UUID.randomUUID().toString(),
            name = clean,
            colorKey = colorKey.ifBlank { "blue" },
            searchEngineId = searchEngine.id,
            isDefault = false,
            createdAt = System.currentTimeMillis(),
        )
        profileDao.upsert(profile)
        return profile
    }

    suspend fun updateProfile(
        id: String,
        name: String,
        colorKey: String,
        searchEngine: SearchEngine,
    ) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        profileDao.updateProfile(id, clean, colorKey.ifBlank { "blue" }, searchEngine.id)
    }

    suspend fun deleteProfileCascade(profileId: String): Boolean {
        if (profileId == BrowserProfileEntity.DEFAULT_PROFILE_ID) return false
        val profile = profileDao.getById(profileId) ?: return false
        if (profile.isDefault) return false
        tabDao.deleteTabsForProfile(profileId)
        tabGroupDao.deleteGroupsForProfile(profileId)
        bookmarkDao.deleteForProfile(profileId)
        savedLoginDao.deleteForProfile(profileId)
        profileDao.deleteNonDefault(profileId)
        return true
    }

    // --- Encrypted Local Login Vault ---

    suspend fun saveLogin(
        profileId: String,
        rawHost: String,
        username: String,
        plaintextPassword: String,
    ): Boolean {
        val host = PrivacyRepository.normalizeHost(rawHost)
        val cleanUser = username.trim()
        if (host.isBlank() || cleanUser.isBlank() || plaintextPassword.isEmpty()) return false
        val encrypted = encryptor(plaintextPassword) ?: return false
        val existing = savedLoginDao.getForHost(profileId, host)
            .firstOrNull { it.username.equals(cleanUser, ignoreCase = true) }
        savedLoginDao.upsert(
            SavedLoginEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                profileId = profileId,
                host = host,
                username = cleanUser,
                encryptedPassword = encrypted,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    fun decryptPassword(login: SavedLoginEntity): String? = decryptor(login.encryptedPassword)

    suspend fun deleteLogin(id: String) {
        savedLoginDao.deleteById(id)
    }

    suspend fun clearLogins() {
        savedLoginDao.clearAll()
    }
}
