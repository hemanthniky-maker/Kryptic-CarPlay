package com.example.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackHandoffSnapshot(
    val url: String,
    val currentTimeSec: Double,
    val wasPlaying: Boolean,
    val sourceDisplayId: Int,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Coordinates instant URL + timestamp handoff from the phone display to the Android Auto display
 * while pausing the source instance so both displays never play duplicate audio.
 */
class PlaybackHandoffCoordinator {

    private val _activeSnapshot = MutableStateFlow<PlaybackHandoffSnapshot?>(null)
    val activeSnapshot: StateFlow<PlaybackHandoffSnapshot?> = _activeSnapshot.asStateFlow()

    private val _pauseSourceDisplayId = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val pauseSourceDisplayId: SharedFlow<Int> = _pauseSourceDisplayId.asSharedFlow()

    fun updateActive(
        url: String,
        currentTimeSec: Double,
        wasPlaying: Boolean,
        displayId: Int
    ) {
        if (url.isBlank() || url.equals("about:blank", ignoreCase = true)) return
        val existing = _activeSnapshot.value
        if (existing != null && existing.sourceDisplayId != displayId && existing.wasPlaying && !wasPlaying) {
            return
        }
        _activeSnapshot.value = PlaybackHandoffSnapshot(
            url = url,
            currentTimeSec = if (currentTimeSec.isFinite() && currentTimeSec >= 0.0) currentTimeSec else 0.0,
            wasPlaying = wasPlaying,
            sourceDisplayId = displayId,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun clearForDisplay(displayId: Int) {
        val current = _activeSnapshot.value ?: return
        if (current.sourceDisplayId == displayId) {
            _activeSnapshot.value = null
        }
    }

    fun consumeForDisplay(targetDisplayId: Int): PlaybackHandoffSnapshot? {
        val snapshot = _activeSnapshot.value ?: return null
        if (snapshot.sourceDisplayId == targetDisplayId) return null
        val ageMs = System.currentTimeMillis() - snapshot.updatedAtMs
        if (ageMs > MAX_HANDOFF_AGE_MS || snapshot.url.isBlank()) return null
        _activeSnapshot.value = null
        _pauseSourceDisplayId.tryEmit(snapshot.sourceDisplayId)
        return snapshot
    }

    companion object {
        private const val MAX_HANDOFF_AGE_MS = 60L * 60L * 1000L
    }
}
