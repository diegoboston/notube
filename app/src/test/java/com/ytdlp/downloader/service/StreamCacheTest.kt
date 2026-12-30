package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.StreamCatalog
import com.ytdlp.downloader.data.StreamFormat
import com.ytdlp.downloader.data.VideoMetadataProbe
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class StreamCacheTest {
    private fun result(query: String = "") = ResolvedStream(
        StreamCatalog(listOf(StreamFormat("https://example.org/media$query", "https", "mp4a", "none"))),
        VideoMetadataProbe(title = "Concert"),
    )

    @Test fun signedUrlsExpireEarlyAndRetryBypassesCache() = runBlocking {
        var now = 0L
        var calls = 0
        val cache = StreamCache(this, { now }) { calls++; result("?id=test&expire=600&more=1") }
        val initial = cache.get("song")
        now = 539_999
        assertSame(initial, cache.get("song"))
        cache.invalidate("song")
        assertNotSame(initial, cache.get("song"))
        assertEquals(2, calls)
        now = 540_000
        cache.get("song")
        assertEquals(3, calls)
    }

    @Test fun entriesWithoutExpiryAreBoundedByAgeAndCapacity() = runBlocking {
        var now = 0L
        var calls = 0
        val cache = StreamCache(this, { now }) { calls++; result() }
        repeat(8) { cache.get("$it") }
        cache.get("0")
        cache.get("8")
        cache.get("1")
        assertEquals(10, calls)
        now = 30 * 60_000L
        cache.get("1")
        assertEquals(11, calls)
    }

    @Test fun playbackCanJoinAnInFlightPrefetchEvenIfTheWaiterLeaves() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var calls = 0
        val cache = StreamCache(this) {
            calls++
            started.complete(Unit)
            finish.await()
            result()
        }
        val prefetch = launch { cache.get("track") }
        started.await()
        val play = async(start = CoroutineStart.UNDISPATCHED) { cache.get("track") }
        prefetch.cancelAndJoin()
        finish.complete(Unit)
        assertSame(play.await(), cache.get("track"))
        assertEquals(1, calls)
    }

    @Test fun failedExtractionIsNotCached() = runBlocking {
        supervisorScope {
            var calls = 0
            val cache = StreamCache(this) {
                if (++calls == 1) error("offline")
                result()
            }
            assertTrue(runCatching { cache.get("song") }.isFailure)
            assertEquals("Concert", cache.get("song").metadata.title)
            assertEquals(2, calls)
        }
    }
}
