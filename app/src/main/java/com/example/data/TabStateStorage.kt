package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Parcel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Stores per-tab WebView navigation history Bundles and compact JPEG tab thumbnails
 * on app-private internal storage for faithful session restore and fast tab grid rendering.
 */
class TabStateStorage(context: Context) {
    private val stateDir = File(context.filesDir, "tab_states").apply { mkdirs() }
    private val thumbDir = File(context.filesDir, "tab_thumbnails").apply { mkdirs() }

    private fun stateFile(tabId: String): File = File(stateDir, "${safeName(tabId)}.state")
    fun thumbnailFile(tabId: String): File = File(thumbDir, "${safeName(tabId)}.jpg")

    private fun safeName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    suspend fun saveWebState(tabId: String, bundle: Bundle): Boolean = withContext(Dispatchers.IO) {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            val bytes = parcel.marshall()
            val target = stateFile(tabId)
            val temp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(temp).use { it.write(bytes) }
            temp.renameTo(target)
        } catch (_: Exception) {
            false
        } finally {
            parcel.recycle()
        }
    }

    suspend fun loadWebState(tabId: String): Bundle? = withContext(Dispatchers.IO) {
        val file = stateFile(tabId)
        if (!file.exists()) return@withContext null
        val parcel = Parcel.obtain()
        try {
            val bytes = file.readBytes()
            if (bytes.isEmpty()) return@withContext null
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            parcel.readBundle(TabStateStorage::class.java.classLoader)
        } catch (_: Exception) {
            null
        } finally {
            parcel.recycle()
        }
    }

    suspend fun saveThumbnail(tabId: String, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        try {
            val target = thumbnailFile(tabId)
            val temp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(temp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            temp.renameTo(target)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadThumbnail(tabId: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = thumbnailFile(tabId)
        if (!file.exists()) return@withContext null
        try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteTabArtifacts(tabId: String) = withContext(Dispatchers.IO) {
        runCatching { stateFile(tabId).delete() }
        runCatching { thumbnailFile(tabId).delete() }
    }

    suspend fun clearAllArtifacts() = withContext(Dispatchers.IO) {
        runCatching { stateDir.listFiles()?.forEach { it.delete() } }
        runCatching { thumbDir.listFiles()?.forEach { it.delete() } }
    }
}
