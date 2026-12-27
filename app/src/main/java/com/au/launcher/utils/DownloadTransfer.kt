package com.au.launcher.utils

import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** One writer per APK. The caller runs this on IO and stores checkpoints separately. */
internal class DownloadTransfer(
    private val client: Call.Factory,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    @Volatile private var call: Call? = null
    @Volatile var paused = false
        private set
    var bytes = 0L
        private set
    var total = -1L
        private set
    var opened = false
        private set

    fun pause() {
        paused = true
        call?.cancel()
    }

    suspend fun run(
        url: String, file: File, savedBytes: Long, savedTotal: Long,
        progress: (Long, Long) -> Unit,
        checkpoint: suspend (Long, Long) -> Unit
    ) {
        // A crash can leave extra uncheckpointed bytes, or a truncated/deleted file.
        bytes = savedBytes.coerceIn(0L, file.length())
        total = savedTotal
        if (total > 0 && bytes >= total) bytes = 0
        val request = Request.Builder().url(url).header("Accept-Encoding", "identity")
        if (bytes > 0) request.header("Range", "bytes=$bytes-")
        val active = client.newCall(request.build())
        call = active
        if (paused) return
        val result = active.execute()
        if (result.code == 416 && bytes > 0) {
            // The old offset is no longer valid. Retry at most once without a Range header.
            result.close()
            return run(url, file, 0, -1, progress, checkpoint)
        }
        result.use { response ->
            val body = response.body ?: throw IOException("Missing APK body")
            val length = body.contentLength()
            when (response.code) {
                200 -> {
                    // The mirror can ignore Range. Never append a full response.
                    bytes = 0
                    total = length
                }
                206 -> {
                    val range = RANGE.matchEntire(response.header("Content-Range").orEmpty())
                        ?: throw IOException("Missing or malformed Content-Range")
                    val (start, end, size) = range.destructured
                    if (start.toLong() != bytes || end.toLong() < bytes || end.toLong() != size.toLong() - 1 ||
                        (length >= 0 && length != size.toLong() - bytes) ||
                        (savedTotal > 0 && savedTotal != size.toLong())) {
                        throw IOException("Mismatched APK range")
                    }
                    total = size.toLong()
                }
                else -> throw IOException("HTTP " + response.code)
            }
            if (paused) return
            RandomAccessFile(file, "rw").use { output ->
                output.setLength(bytes)
                output.seek(bytes)
                opened = true
                checkpoint(bytes, total)
                progress(bytes, total)
                var lastSave = nowMs()
                var lastUi = lastSave
                val buffer = ByteArray(64 * 1024)
                val input = body.byteStream()
                while (!paused) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (total >= 0 && bytes + count > total) throw IOException("Oversized APK")
                    output.write(buffer, 0, count)
                    bytes += count
                    val now = nowMs()
                    if (now - lastUi >= 200) {
                        progress(bytes, total)
                        lastUi = now
                    }
                    if (now - lastSave >= 1500) {
                        checkpoint(bytes, total)
                        lastSave = now
                    }
                }
                if (!paused && (bytes == 0L || (total >= 0 && total != bytes))) {
                    throw IOException("Incomplete APK")
                }
            }
        }
    }

    private companion object {
        val RANGE = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)", RegexOption.IGNORE_CASE)
    }
}
