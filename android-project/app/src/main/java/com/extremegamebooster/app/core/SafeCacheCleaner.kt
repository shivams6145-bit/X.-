package com.extremegamebooster.app.core

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CacheCleanupResult(
    val bytesCleared: Long,
    val filesRemoved: Int,
    val note: String
)

/**
 * Safely clears only this application's own temporary cache directories.
 * Android 9–16 forbids third-party apps from deleting other apps' private caches
 * without root/OEM privileges — that boundary is explained honestly.
 */
object SafeCacheCleaner {

    suspend fun clearOwnAppCaches(context: Context): CacheCleanupResult =
        withContext(Dispatchers.IO) {
            var bytes = 0L
            var files = 0

            val targets = listOfNotNull(
                context.cacheDir,
                context.externalCacheDir
            ) + context.externalCacheDirs.filterNotNull()

            targets.distinctBy { it.absolutePath }.forEach { dir ->
                val (b, f) = deleteChildrenSafely(dir)
                bytes += b
                files += f
            }

            CacheCleanupResult(
                bytesCleared = bytes,
                filesRemoved = files,
                note = "Cleared $files temporary file(s) from this app's cache (${bytes / 1024L} KB). Android protects other apps' private caches; open Storage Settings to trim device-wide caches."
            )
        }

    fun openStorageSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun deleteChildrenSafely(dir: File): Pair<Long, Int> {
        if (!dir.exists() || !dir.isDirectory) return 0L to 0
        var clearedBytes = 0L
        var removedCount = 0
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val (subB, subF) = deleteChildrenSafely(child)
                clearedBytes += subB
                removedCount += subF
                if (child.delete()) removedCount++
            } else {
                val len = child.length()
                if (child.delete()) {
                    clearedBytes += len
                    removedCount++
                }
            }
        }
        return clearedBytes to removedCount
    }
}
