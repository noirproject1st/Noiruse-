package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class OfflinePageStorage(context: Context) {
    private val appContext = context.applicationContext
    private val dir: File = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }

    fun archiveFile(id: String): File {
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$id.mht")
    }

    fun isInsideOfflineDir(path: String): Boolean {
        return runCatching {
            val dirPath = dir.canonicalPath + File.separator
            val targetPath = File(path).canonicalPath
            targetPath.startsWith(dirPath)
        }.getOrDefault(false)
    }

    suspend fun deleteArchive(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (file.exists() && isInsideOfflineDir(file.path)) {
                file.delete()
            }
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    companion object {
        const val DIR_NAME = "offline_pages"
    }
}
