package com.kurumi.hentai.data.repository

import com.kurumi.hentai.data.local.HistoryDao
import com.kurumi.hentai.data.local.HistoryEntity
import com.kurumi.hentai.domain.model.HistoryItem
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Progress storage for the resume feature.
 *
 * When incognito mode is on, every write is skipped at this single choke point, so no
 * caller (native player, embed host, future screens) can leak a viewing into history.
 */
class HistoryRepository(
    private val dao: HistoryDao,
    private val isIncognito: suspend () -> Boolean = { false },
) {

    val history: Flow<List<HistoryItem>> = dao.observeAll().map { rows -> rows.map(HistoryEntity::toItem) }

    suspend fun positionFor(videoId: String): Long? = dao.positionFor(videoId)

    suspend fun record(video: Video, positionMs: Long, durationMs: Long) {
        if (isIncognito()) return
        val duration = if (durationMs > 0L) durationMs else video.durationMs
        if (positionMs < MIN_RECORD_MS) return
        dao.upsert(
            HistoryEntity(
                videoId = video.id,
                title = video.title,
                thumbnailUrl = video.thumbnailUrl,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                watchedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Records a visit for players that cannot report a position (embedded players). */
    suspend fun markWatched(video: Video) {
        if (isIncognito()) return
        dao.upsert(
            HistoryEntity(
                videoId = video.id,
                title = video.title,
                thumbnailUrl = video.thumbnailUrl,
                positionMs = 0L,
                durationMs = video.durationMs.coerceAtLeast(0L),
                watchedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun remove(videoId: String) = dao.delete(videoId)

    suspend fun clear() = dao.clear()

    private companion object {
        const val MIN_RECORD_MS = 1_000L
    }
}

private fun HistoryEntity.toItem() = HistoryItem(
    videoId = videoId,
    title = title,
    thumbnailUrl = thumbnailUrl,
    positionMs = positionMs,
    durationMs = durationMs,
    watchedAt = watchedAt,
)
