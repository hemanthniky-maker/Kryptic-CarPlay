package com.example.data

import kotlinx.coroutines.flow.Flow

class ParkPlayRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val localVideoProgressDao: LocalVideoProgressDao
) {
    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getAllBookmarks()
    val history: Flow<List<HistoryEntity>> = historyDao.getRecentHistory()
    val localVideoProgress: Flow<List<LocalVideoProgressEntity>> = localVideoProgressDao.observeAll()

    suspend fun seedDefaultsIfEmpty() {
        if (bookmarkDao.getCount() == 0) {
            bookmarkDao.insertAll(ParkPlayDatabase.defaultBookmarks)
        }
    }

    suspend fun saveBookmark(bookmark: BookmarkEntity) {
        if (bookmark.id == 0) {
            bookmarkDao.insert(bookmark)
        } else {
            bookmarkDao.update(bookmark)
        }
    }

    suspend fun deleteBookmarkById(id: Int) = bookmarkDao.deleteById(id)

    suspend fun deleteBookmarkByUrl(url: String) = bookmarkDao.deleteByUrl(url)

    suspend fun recordHistory(title: String, url: String) {
        if (url.isBlank() || url == "about:blank") return
        // Keep history clean without duplicate consecutive rows for same URL
        historyDao.deleteByUrl(url)
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryById(id: Int) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun getLocalVideoProgress(uri: String): LocalVideoProgressEntity? =
        localVideoProgressDao.getByUri(uri)

    suspend fun saveLocalVideoProgress(progress: LocalVideoProgressEntity) =
        localVideoProgressDao.upsert(progress)

    suspend fun deleteLocalVideoProgress(uri: String) =
        localVideoProgressDao.deleteByUri(uri)
}
