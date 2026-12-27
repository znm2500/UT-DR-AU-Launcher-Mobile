package com.au.launcher

import com.au.launcher.utils.DownloadTransfer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class DownloadTransferTest {
    @get:Rule val temp = TemporaryFolder()
    private val file by lazy { temp.newFile("game.apk") }
    private var range: String? = null
    private var time = 0L
    private val updates = mutableListOf<Long>()
    private val saves = mutableListOf<Long>()

    // Intercept requests in-memory. No live mirror, timeouts, or wall-clock timing in tests.
    private fun transfer(data: ByteArray, contentRange: String? = null): DownloadTransfer {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            range = chain.request().header("Range")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (contentRange == null) 200 else 206).message("OK")
                .apply { if (contentRange != null) header("Content-Range", contentRange) }
                .body(data.toResponseBody()).build()
        }.build()
        return DownloadTransfer(client) { time.also { time += 50 } }
    }

    private fun run(transfer: DownloadTransfer, offset: Long = 0, total: Long = -1) = runBlocking {
        transfer.run("https://example.invalid/game.apk", file, offset, total,
            progress = { bytes, _ -> updates.add(bytes) },
            checkpoint = { bytes, _ -> saves.add(bytes) })
    }

    @Test fun serverIgnoringRangeReplacesOldFile() {
        file.writeText("old bytes that must be truncated")
        run(transfer("new".toByteArray()), 4, 20)
        assertEquals("bytes=4-", range)
        assertEquals("new", file.readText())
        assertEquals(listOf(0L), saves)
    }

    @Test fun rejectedRangeRetriesOnceFromZero() {
        file.writeText("stale")
        val headers = mutableListOf<String?>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val requested = chain.request().header("Range")
            headers.add(requested)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (requested == null) 200 else 416).message("response")
                .body("new".toByteArray().toResponseBody()).build()
        }.build()
        run(DownloadTransfer(client), 5, 15)
        assertEquals(listOf("bytes=5-", null), headers)
        assertEquals("new", file.readText())
    }

    @Test fun resumesFromActualFileLengthWhenCheckpointIsAhead() {
        file.writeText("abc")
        run(transfer("def".toByteArray(), "bytes 3-5/6"), 4, 6)
        assertEquals("bytes=3-", range)
        assertEquals("abcdef", file.readText())
    }

    @Test fun resumesFromLastCheckpointWhenFileIsAhead() {
        file.writeText("abcXYZextra")
        run(transfer("def".toByteArray(), "bytes 3-5/6"), 3, 6)
        assertEquals("bytes=3-", range)
        assertEquals("abcdef", file.readText())
    }

    @Test fun rejectsWrongOffsetAndPartialBodyBeforeWriting() {
        file.writeText("abc")
        for (header in listOf("bytes 2-4/5", "bytes 3-4/6", "bytes 3-6/7", "invalid")) {
            assertThrows(IOException::class.java) { run(transfer("def".toByteArray(), header), 3, 6) }
            assertEquals("abc", file.readText())
        }
    }

    @Test fun rateLimitsUiAndDiskIndependently() {
        val payload = ByteArray(4 * 1024 * 1024) { it.toByte() }
        run(transfer(payload))
        assertNull(range)
        // A source can return less than the requested 64 KiB. Check elapsed time, not chunk size.
        val elapsed = time - 50L
        assertTrue(elapsed >= 3000)
        assertEquals(1 + elapsed / 200, updates.size.toLong())
        assertEquals(1 + elapsed / 1500, saves.size.toLong())
        assertArrayEquals(payload, file.readBytes())
    }

    @Test fun pauseStopsWriteLoopAndCanResume() = runBlocking {
        val payload = ByteArray(512 * 1024) { it.toByte() }
        val active = transfer(payload)
        active.run("https://example.invalid/game.apk", file, 0, -1,
            progress = { bytes, _ -> if (bytes > 0) active.pause() }, checkpoint = { _, _ -> })
        assertTrue(active.paused)
        val offset = active.bytes
        assertTrue(offset in 1L until payload.size.toLong())
        assertEquals(offset, file.length())
        val tail = payload.copyOfRange(offset.toInt(), payload.size)
        run(transfer(tail, "bytes $offset-524287/524288"), offset, payload.size.toLong())
        assertArrayEquals(payload, file.readBytes())
    }
}
