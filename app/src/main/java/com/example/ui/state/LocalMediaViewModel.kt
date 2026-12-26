package com.example.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LocalVideoProgressEntity
import com.example.data.ParkPlayRepository
import com.example.util.LocalVideoItem
import com.example.util.LocalVideoScanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LocalMediaUiState(
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val videos: List<LocalVideoItem> = emptyList(),
    val folders: List<String> = emptyList(),
    val selectedFolder: String? = null,
    val searchQuery: String = "",
    val activeVideo: LocalVideoItem? = null
) {
    val continueWatching: List<LocalVideoItem>
        get() = videos
            .filter { it.hasResumePoint }
            .sortedByDescending { it.lastPlayedAt }
            .take(10)

    val filteredVideos: List<LocalVideoItem>
        get() = videos.filter { item ->
            val matchesFolder = selectedFolder == null || item.folderName == selectedFolder
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.fileName.contains(q, ignoreCase = true) ||
                item.folderName.contains(q, ignoreCase = true)
            matchesFolder && matchesQuery
        }
}

class LocalMediaViewModel(
    private val repository: ParkPlayRepository
) : ViewModel() {

    private val rawVideos = MutableStateFlow<List<LocalVideoItem>>(emptyList())
    private val hasPermission = MutableStateFlow(false)
    private val isScanning = MutableStateFlow(false)
    private val selectedFolder = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val activeVideo = MutableStateFlow<LocalVideoItem?>(null)

    private val progressMap: StateFlow<Map<String, LocalVideoProgressEntity>> =
        repository.localVideoProgress
            .combine(MutableStateFlow(Unit)) { list, _ -> list.associateBy { it.uri } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val uiState: StateFlow<LocalMediaUiState> = combine(
        hasPermission,
        isScanning,
        rawVideos,
        progressMap,
        selectedFolder,
        searchQuery,
        activeVideo
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val perm = values[0] as Boolean
        val scanning = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val videos = values[2] as List<LocalVideoItem>
        @Suppress("UNCHECKED_CAST")
        val progressByUri = values[3] as Map<String, LocalVideoProgressEntity>
        val folder = values[4] as String?
        val query = values[5] as String
        val active = values[6] as LocalVideoItem?

        val merged = videos.map { item ->
            val saved = progressByUri[item.uriString]
            if (saved != null) {
                item.copy(
                    savedPositionMs = saved.positionMs,
                    savedSubtitleUri = saved.externalSubtitleUri,
                    lastPlayedAt = saved.lastPlayedAt,
                    durationMs = if (item.durationMs > 0L) item.durationMs else saved.durationMs
                )
            } else {
                item
            }
        }
        val folderNames = merged.map { it.folderName }.distinct().sorted()
        LocalMediaUiState(
            hasPermission = perm,
            isScanning = scanning,
            videos = merged,
            folders = folderNames,
            selectedFolder = if (folder != null && folder in folderNames) folder else null,
            searchQuery = query,
            activeVideo = active
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalMediaUiState())

    fun refreshPermissionAndScan(context: Context) {
        val granted = LocalVideoScanner.hasVideoScanPermission(context)
        hasPermission.value = granted
        if (granted) {
            scanVideos(context)
        }
    }

    fun onPermissionResult(context: Context, granted: Boolean) {
        hasPermission.value = granted
        if (granted) {
            scanVideos(context)
        }
    }

    fun scanVideos(context: Context) {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            try {
                rawVideos.value = LocalVideoScanner.scanDeviceVideos(context)
            } finally {
                isScanning.value = false
            }
        }
    }

    fun selectFolder(folder: String?) {
        selectedFolder.value = folder
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openVideo(context: Context, item: LocalVideoItem) {
        viewModelScope.launch {
            val saved = repository.getLocalVideoProgress(item.uriString)
            val discoveredSub = saved?.externalSubtitleUri
                ?: LocalVideoScanner.findMatchingSidecarSubtitle(context, item.fileName)?.toString()
            activeVideo.value = item.copy(
                savedPositionMs = saved?.positionMs ?: item.savedPositionMs,
                savedSubtitleUri = discoveredSub,
                lastPlayedAt = saved?.lastPlayedAt ?: item.lastPlayedAt
            )
        }
    }

    fun openPickedDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            val item = LocalVideoScanner.buildItemFromDocumentUri(context, uri)
            val saved = repository.getLocalVideoProgress(item.uriString)
            activeVideo.value = item.copy(
                savedPositionMs = saved?.positionMs ?: 0L,
                savedSubtitleUri = saved?.externalSubtitleUri,
                lastPlayedAt = saved?.lastPlayedAt ?: 0L
            )
        }
    }

    fun closeActiveVideo() {
        activeVideo.value = null
    }

    fun savePlaybackProgress(
        item: LocalVideoItem,
        positionMs: Long,
        durationMs: Long,
        externalSubtitleUri: String?
    ) {
        if (positionMs < 0L) return
        viewModelScope.launch {
            val effectiveDuration = if (durationMs > 0L) durationMs else item.durationMs
            val cleanPosition = if (effectiveDuration > 0L && positionMs >= effectiveDuration - 5_000L) {
                0L
            } else {
                positionMs
            }
            repository.saveLocalVideoProgress(
                LocalVideoProgressEntity(
                    uri = item.uriString,
                    title = item.title,
                    positionMs = cleanPosition,
                    durationMs = effectiveDuration,
                    lastPlayedAt = System.currentTimeMillis(),
                    externalSubtitleUri = externalSubtitleUri
                )
            )
        }
    }

    fun clearSavedPosition(item: LocalVideoItem) {
        viewModelScope.launch {
            val existing = repository.getLocalVideoProgress(item.uriString)
            repository.saveLocalVideoProgress(
                LocalVideoProgressEntity(
                    uri = item.uriString,
                    title = item.title,
                    positionMs = 0L,
                    durationMs = item.durationMs,
                    lastPlayedAt = System.currentTimeMillis(),
                    externalSubtitleUri = existing?.externalSubtitleUri ?: item.savedSubtitleUri
                )
            )
        }
    }

    class Factory(private val repository: ParkPlayRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LocalMediaViewModel(repository) as T
        }
    }
}
