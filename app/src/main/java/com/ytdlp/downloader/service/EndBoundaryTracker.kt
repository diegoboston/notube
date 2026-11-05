package com.ytdlp.downloader.service

/**
 * Hysteresis gate deciding when a playhead "reaches" a video's END
 * bookmark, fed by the poll in [PlaybackHub.watchEndBoundary].
 *
 * The boundary only fires for a playhead that has been observed *below*
 * [endPositionMs] at least once and then arrives at/past it. That single
 * rule gives the END button the same feel as the START button: marking
 * an END at (or behind) the live playhead never cuts the current pass
 * short — the cut applies from the next pass through the section. It
 * also means a seek forward past END stops there, a fresh load at 0:00
 * (or at the START bookmark) arms normally, and the loop restart — which
 * drops the playhead below END — re-arms itself automatically.
 */
internal class EndBoundaryTracker(
    private val endPositionMs: Long,
    initialPositionMs: Long,
) {
    private var seenBelowEnd = initialPositionMs < endPositionMs

    /**
     * Feed the freshly polled playhead position. Returns true exactly
     * once per crossing of the END boundary (until the playhead dips
     * below it again).
     */
    fun onPosition(positionMs: Long): Boolean {
        if (positionMs < endPositionMs) {
            seenBelowEnd = true
            return false
        }
        if (!seenBelowEnd) return false
        seenBelowEnd = false
        return true
    }
}
