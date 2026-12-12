package com.dertefter.wearfiles.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.dertefter.wearable.data.repository.FileManagerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

class FileManagerRepositoryImpl @Inject constructor(
    @param:ApplicationContext
    private val context: Context
) : FileManagerRepository {

    private val refreshTrigger = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    private val tickerFlow = flow {
        while (true) {
            emit(Unit)
            delay(2000.milliseconds)
        }
    }

    override fun getFiles(path: String): Flow<Result<List<File>>> = combine(
        refreshTrigger.onStart { emit(Unit) },
        tickerFlow
    ) { _, _ ->
        runCatching {
            val file = File(path)
            if (!file.exists()) throw IllegalArgumentException("Path does not exist: $path")
            if (!file.isDirectory) throw IllegalArgumentException("Path is not a directory: $path")

            file.listFiles()?.toList()
                ?: throw IllegalStateException("Cannot list files for: $path")
        }
    }.flowOn(Dispatchers.IO)

    override fun getFileName(path: String): Result<String> {
        return runCatching {
            val file = File(path)
            file.name
        }
    }

    override suspend fun rename(path: String, newName: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)

            if (!file.exists()) throw IllegalArgumentException("File does not exist: $path")
            if (newName.isBlank()) throw IllegalArgumentException("New name cannot be empty")

            val newFile = File(file.parent, newName)

            val success = file.renameTo(newFile)
            if (!success) {
                throw IOException("Failed to rename file from $path to ${newFile.path}")
            }
            MediaScannerConnection.scanFile(context, arrayOf(path, newFile.absolutePath), null, null)
            refreshTrigger.emit(Unit)
            true
        }
    }

    override suspend fun getParentFilePath(path: String): String? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            file.parent
        } catch (_: Exception) {
            null
        }
    }

    override fun hasFileAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val readStorage = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            val writeStorage = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            readStorage && writeStorage
        }
    }

    override fun hasImagesAccess(): Boolean {
        if (hasFileAccess()) {
            return true
        }
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_IMAGES
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                else -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
            }
        } catch (_: Exception) {
            return false
        }
    }

    override fun hasVideosAccess(): Boolean {
        if (hasFileAccess()) {
            return true
        }
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VIDEO
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                else -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
            }
        } catch (_: Exception) {
            return false
        }
    }

    override fun hasAudioAccess(): Boolean {
        if (hasFileAccess()) {
            return true
        }
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_AUDIO
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                else -> {
                    return ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                }
            }
        } catch (_: Exception) {
            return false
        }
    }

    override fun getFileByPath(path: String): File? {
        return try {
            File(path)
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun delete(path: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)

            if (!file.exists()) throw IllegalArgumentException("File does not exist: ${file.path}")

            val deleted = if (file.isDirectory) {
                file.deleteRecursively() || deleteDirectoryWithFallback(file)
            } else {
                file.delete() || deleteViaMediaStore(file)
            }

            if (!deleted || file.exists()) {
                throw IOException("Failed to delete file: ${file.path}")
            }

            MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
            refreshTrigger.emit(Unit)
            true
        }
    }

    override suspend fun delete(paths: List<String>): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            var anyDeleted = false
            var allSucceeded = true
            for (path in paths) {
                val res = delete(path)
                if (res.isSuccess && res.getOrDefault(false)) {
                    anyDeleted = true
                } else {
                    allSucceeded = false
                }
            }
            if (anyDeleted) refreshTrigger.emit(Unit)
            if (!allSucceeded) {
                throw IOException("Failed to delete one or more files")
            }
            true
        }
    }

    private fun deleteViaMediaStore(file: File): Boolean {
        return try {
            var deleted = false
            val contentResolver = context.contentResolver

            val filesUri = MediaStore.Files.getContentUri("external")
            val selection = "${MediaStore.Files.FileColumns.DATA} = ?"
            val selectionArgs = arrayOf(file.absolutePath)

            val count = contentResolver.delete(filesUri, selection, selectionArgs)
            if (count > 0) {
                deleted = true
            }

            if (!deleted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val downloadsUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val downloadsCount = contentResolver.delete(downloadsUri, selection, selectionArgs)
                if (downloadsCount > 0) {
                    deleted = true
                }
            }

            if (!deleted) {
                val projection = arrayOf(MediaStore.Files.FileColumns._ID)
                contentResolver.query(filesUri, projection, selection, selectionArgs, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                        val itemUri = ContentUris.withAppendedId(filesUri, id)
                        val c = contentResolver.delete(itemUri, null, null)
                        if (c > 0) deleted = true
                    }
                }
            }
            deleted
        } catch (_: Exception) {
            false
        }
    }

    private fun deleteDirectoryWithFallback(dir: File): Boolean {
        val children = dir.listFiles() ?: return dir.delete()
        for (child in children) {
            if (child.isDirectory) {
                deleteDirectoryWithFallback(child)
            } else {
                if (!child.delete()) {
                    deleteViaMediaStore(child)
                }
            }
        }
        return dir.delete()
    }

    override suspend fun createDirectory(path: String, name: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val newDir = File(path, name)

            if (newDir.exists()) throw IllegalStateException("Directory already exists: ${newDir.path}")

            val success = newDir.mkdirs()
            if (!success) {
                throw IOException("Failed to create directory: ${newDir.path}")
            }
            refreshTrigger.emit(Unit)
            true
        }
    }

    override fun getBasePath(): String {
        return Environment.getExternalStorageDirectory().absolutePath
    }

    override fun canNavigateUpFrom(path: String): Boolean {
        val homePath = getBasePath()
        return path.startsWith(homePath) && path != homePath
    }

    private fun isReceivedFolder(file: File): Boolean {
        val downloadsPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
        val receivedPath = File(downloadsPath, "Received").absolutePath
        return file.absolutePath == receivedPath || file.absolutePath.startsWith(receivedPath + File.separator)
    }

    override suspend fun canBeRenamed(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(path)

            if (!file.exists()) return@withContext false

            if (isReceivedFolder(file)) return@withContext true

            val parent = file.parentFile ?: return@withContext false

            if (parent.canWrite()) return@withContext true

            if (hasFileAccess()) return@withContext true

            file.canWrite()
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun canBeRenamed(paths: List<String>): Boolean {
        return paths.all { canBeRenamed(it) }
    }

    override suspend fun canBeDeleted(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(path)

            if (!file.exists()) return@withContext false

            if (isReceivedFolder(file)) return@withContext true

            val parent = file.parentFile ?: return@withContext false
            if (parent.canWrite()) return@withContext true

            if (hasFileAccess()) return@withContext true

            file.canWrite()
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun canBeDeleted(paths: List<String>): Boolean {
        return paths.all { canBeDeleted(it) }
    }

    override suspend fun canCreateDirHere(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val dir = File(path)

            if (!dir.exists() || !dir.isDirectory) return@withContext false

            val downloadsPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
            val receivedPath = File(downloadsPath, "Received").absolutePath
            if (dir.absolutePath == downloadsPath || dir.absolutePath == receivedPath || dir.absolutePath.startsWith(receivedPath + File.separator)) {
                return@withContext true
            }

            if (dir.canWrite()) return@withContext true

            hasFileAccess()
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun isDirectory(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            file.isDirectory
        } catch (_: Exception) {
            false
        }
    }
}
