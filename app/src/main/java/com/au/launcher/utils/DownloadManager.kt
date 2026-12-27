package com.au.launcher.utils

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private val Context.dataStore by preferencesDataStore(
    name = "downloads"
)
data class DownloadState(
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val progress: Int = 0,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val error: String? = null
)

class DownloadManager private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: DownloadManager? = null

        fun getInstance(context: Context): DownloadManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DownloadManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val states = ConcurrentHashMap<String, MutableStateFlow<DownloadState?>>()
    private val transfers = mutableMapOf<String, DownloadTransfer>()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val persistence = DownloadPersistence(context.dataStore)

    private fun stateFor(id: String) = states.computeIfAbsent(id) { MutableStateFlow(null) }
    fun observe(id: String): StateFlow<DownloadState?> = stateFor(id)
    fun getDownloadState(id: String) = states[id]?.value

    init {
        scope.launch {
            for (record in persistence.getAll()) {
                val length = File(record.savePath).length()
                val bytes = record.downloadedBytes.coerceIn(0, length)
                stateFor(record.gameId).compareAndSet(null, snapshot(bytes, record.totalBytes, paused = true))
            }
        }
    }

    @Synchronized
    fun startDownload(gameId: String, url: String, fileName: String) {
        if (gameId in transfers) return
        val transfer = DownloadTransfer(client)
        transfers[gameId] = transfer
        val state = stateFor(gameId)
        val previous = state.value?.takeUnless { it.progress == 100 } ?: DownloadState()
        state.value = previous.copy(isDownloading = true, isPaused = false, error = null)
        scope.launch {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val file = File(dir, fileName)
            val checkpoint: suspend (Long, Long) -> Unit = { bytes, total ->
                persistence.save(gameId, url, bytes, total, file.absolutePath)
            }
            var failure: String? = null
            try {
                val saved = persistence.load(gameId)?.takeIf { it.url == url && it.savePath == file.absolutePath }
                transfer.run(url, file, saved?.downloadedBytes ?: 0, saved?.totalBytes ?: -1,
                    progress = { bytes, total -> state.value = snapshot(bytes, total) },
                    checkpoint = checkpoint
                )
                if (!transfer.paused) persistence.remove(gameId)
            } catch (e: Exception) {
                failure = e.message ?: "Download failed"
                if (!transfer.paused) android.util.Log.e("DownloadManager", "Download failed for $gameId", e)
            }
            val complete = !transfer.paused && failure == null
            if (!complete && transfer.opened) {
                runCatching { checkpoint(transfer.bytes, transfer.total) }.onFailure {
                    android.util.Log.e("DownloadManager", "Cannot save progress", it)
                }
            }
            val finalState = when {
                complete -> DownloadState(progress = 100, downloadedBytes = transfer.bytes, totalBytes = transfer.bytes)
                transfer.paused -> snapshot(transfer.bytes, transfer.total, paused = true)
                else -> snapshot(transfer.bytes, transfer.total).copy(isDownloading = false, error = failure)
            }
            synchronized(this@DownloadManager) {
                transfers.remove(gameId)
                state.value = finalState
            }
            if (complete) withContext(Dispatchers.Main) { installApk(file.absolutePath, gameId) }
        }
    }

    private fun snapshot(bytes: Long, total: Long, paused: Boolean = false) = DownloadState(
        isDownloading = !paused, isPaused = paused, downloadedBytes = bytes, totalBytes = total,
        progress = if (total > 0) (bytes * 100 / total).toInt().coerceIn(0, 99) else 0
    )

    @Synchronized
    fun pauseDownload(gameId: String) {
        transfers[gameId]?.pause()
    }

    private fun installApk(filePath: String, gameId: String) {
        val apkFile = File(filePath)
        if (!apkFile.exists()) {
            android.util.Log.e("DownloadManager", "APK file does not exist: $filePath")
            return
        }

        // Store mapping for cleanup after install
        val packageName = PackageUtils.getPackageNameFromId(gameId)
        context.getSharedPreferences("install_cleanup", Context.MODE_PRIVATE)
            .edit()
            .putString(packageName, filePath)
            .apply()

        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            android.util.Log.d("DownloadManager", "Started install activity for: $gameId")
        } catch (e: Exception) {
            android.util.Log.e("DownloadManager", "Failed to start install activity", e)
        }
    }

    private inner class DownloadPersistence(private val dataStore: DataStore<Preferences>) {
        suspend fun save(gameId: String, url: String, downloadedBytes: Long, totalBytes: Long, savePath: String) {
            val key = stringPreferencesKey(gameId)
            val value = "$url|$downloadedBytes|$totalBytes|$savePath"
            dataStore.edit { prefs ->
                prefs[key] = value
            }
        }

        suspend fun load(gameId: String): DownloadRecord? {
            val key = stringPreferencesKey(gameId)
            val prefs = dataStore.data.first()
            val value = prefs[key] ?: return null
            val parts = value.split("|")
            if (parts.size == 4) {
                return DownloadRecord(
                    gameId = gameId,
                    url = parts[0],
                    downloadedBytes = parts[1].toLongOrNull() ?: 0L,
                    totalBytes = parts[2].toLongOrNull() ?: -1L,
                    savePath = parts[3]
                )
            }
            return null
        }

        suspend fun remove(gameId: String) {
            val key = stringPreferencesKey(gameId)
            dataStore.edit { prefs ->
                prefs.remove(key)
            }
        }

        suspend fun getAll(): List<DownloadRecord> {
            val prefs = dataStore.data.first()
            return prefs.asMap().mapNotNull { (key, value) ->
                val gameId = key.name
                val str = value as? String ?: return@mapNotNull null
                val parts = str.split("|")
                if (parts.size == 4) {
                    DownloadRecord(
                        gameId = gameId,
                        url = parts[0],
                        downloadedBytes = parts[1].toLongOrNull() ?: 0L,
                        totalBytes = parts[2].toLongOrNull() ?: -1L,
                        savePath = parts[3]
                    )
                } else null
            }
        }
    }

    private data class DownloadRecord(
        val gameId: String,
        val url: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val savePath: String
    )
}
