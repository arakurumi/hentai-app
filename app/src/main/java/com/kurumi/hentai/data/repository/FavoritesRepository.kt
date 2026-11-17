package com.kurumi.hentai.data.repository

import com.kurumi.hentai.data.local.FavoriteDao
import com.kurumi.hentai.data.local.FavoriteEntity
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Favourites backed by Room. No account, no network. */
class FavoritesRepository(private val dao: FavoriteDao) {

    val favorites: Flow<List<Video>> = dao.observeAll().map { rows -> rows.map(FavoriteEntity::toVideoStub) }

    val favoriteIds: Flow<Set<String>> = dao.observeIds().map { it.toSet() }

    fun observeIsFavorite(videoId: String): Flow<Boolean> = dao.observeIsFavorite(videoId)

    suspend fun isFavorite(videoId: String): Boolean = dao.isFavorite(videoId)

    /** Returns true when the video is now a favourite. */
    suspend fun toggle(video: Video): Boolean {
        val exists = dao.isFavorite(video.id)
        if (exists) {
            dao.delete(video.id)
        } else {
            dao.upsert(video.toEntity())
        }
        return !exists
    }

    suspend fun remove(videoId: String) = dao.delete(videoId)

    suspend fun clear() = dao.clear()
}

private fun Video.toEntity() = FavoriteEntity(
    videoId = id,
    title = title,
    thumbnailUrl = thumbnailUrl,
    durationMs = durationMs,
    category = category,
    savedAt = System.currentTimeMillis(),
)

/** Card-sized stand-in: the detail screen re-fetches the full entry. */
private fun FavoriteEntity.toVideoStub() = Video(
    id = videoId,
    title = title,
    description = "",
    thumbnailUrl = thumbnailUrl,
    streamingUrl = "",
    streamingType = StreamingType.PROGRESSIVE,
    durationMs = durationMs,
    category = category,
    releaseDate = "",
    viewCount = 0L,
)
