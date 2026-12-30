package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.StreamCatalog
import com.ytdlp.downloader.data.VideoMetadataProbe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

internal data class ResolvedStream(val catalog: StreamCatalog, val metadata: VideoMetadataProbe)

/** Signed URLs and request headers live only in memory. A waiter can leave without
 * cancelling the extraction another player or prefetch is waiting on. */
internal class StreamCache(
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val extract: suspend (String) -> ResolvedStream,
) {
    private data class Entry(val value: ResolvedStream, val until: Long)
    private val entries = LinkedHashMap<String, Entry>(8, 0.75f, true)
    private val pending = mutableMapOf<String, Deferred<ResolvedStream>>()
    private val expiry = Regex("""[?&](?:expire|expires)=(\d+)(?:&|$)""", RegexOption.IGNORE_CASE)

    @Synchronized
    fun invalidate(url: String) {
        entries.remove(url)
    }

    suspend fun get(url: String): ResolvedStream {
        val task = synchronized(this) {
            val time = now()
            entries.values.removeAll { it.until <= time }
            entries[url]?.let { return it.value }
            pending[url] ?: scope.async(start = CoroutineStart.LAZY) {
                val value = extract(url)
                val expires = value.catalog.formats.asSequence().filter { it.direct }
                    .mapNotNull { expiry.find(it.url.orEmpty())?.groupValues?.get(1)?.toLongOrNull() }
                    .minOrNull()
                val until = minOf(now() + 30 * 60_000L, expires?.let { it * 1000L - 60_000L } ?: Long.MAX_VALUE)
                synchronized(this@StreamCache) {
                    if (until > now()) {
                        entries[url] = Entry(value, until)
                        if (entries.size > 8) entries.remove(entries.keys.first())
                    }
                }
                value
            }.also { created ->
                pending[url] = created
                created.invokeOnCompletion { synchronized(this) { pending.remove(url, created) } }
            }
        }
        return task.await()
    }
}
