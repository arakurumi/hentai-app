package com.kurumi.hentai.data.repository

import com.kurumi.hentai.data.local.HistoryDao
import com.kurumi.hentai.data.local.HistoryEntity
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRepositoryTest {

    private class FakeHistoryDao : HistoryDao {
        private val rows = MutableStateFlow<List<HistoryEntity>>(emptyList())

        override fun observeAll(): Flow<List<HistoryEntity>> = rows

        override suspend fun positionFor(videoId: String): Long? =
            rows.value.firstOrNull { it.videoId == videoId }?.positionMs

        override suspend fun upsert(entity: HistoryEntity) {
            rows.value = rows.value.filterNot { it.videoId == entity.videoId } + entity
        }

        override suspend fun delete(videoId: String) {
            rows.value = rows.value.filterNot { it.videoId == videoId }
        }

        override suspend fun clear() {
            rows.value = emptyList()
        }
    }

    private val dao = FakeHistoryDao()
    private var incognito = false
    private val repository = HistoryRepository(dao, isIncognito = { incognito })

    @Test
    fun `records progress and exposes the position`() = runTest {
        repository.record(testVideo, positionMs = 42_000L, durationMs = 120_000L)

        assertEquals(42_000L, repository.positionFor("v1"))

        val history = repository.history.first()
        assertEquals(1, history.size)
        assertEquals(42_000L, history.single().positionMs)
        assertEquals(0.35f, history.single().progressFraction, 0.001f)
    }

    @Test
    fun `ignores the first second of playback`() = runTest {
        repository.record(testVideo, positionMs = 500L, durationMs = 120_000L)

        assertNull(repository.positionFor("v1"))
        assertTrue(repository.history.first().isEmpty())
    }

    @Test
    fun `falls back to catalogue duration when the player reports none`() = runTest {
        repository.record(testVideo, positionMs = 10_000L, durationMs = 0L)

        assertEquals(testVideo.durationMs, repository.history.first().single().durationMs)
    }

    @Test
    fun `clear removes all rows`() = runTest {
        repository.record(testVideo, 10_000L, 120_000L)
        repository.clear()

        assertTrue(repository.history.first().isEmpty())
        assertNull(repository.positionFor("v1"))
    }

    @Test
    fun `incognito skips progress and visit writes`() = runTest {
        incognito = true

        repository.record(testVideo, 42_000L, 120_000L)
        repository.markWatched(testVideo)

        assertNull(repository.positionFor("v1"))
        assertTrue(repository.history.first().isEmpty())
    }

    @Test
    fun `turning incognito off resumes recording`() = runTest {
        incognito = true
        repository.record(testVideo, 42_000L, 120_000L)
        incognito = false

        repository.record(testVideo, 50_000L, 120_000L)

        assertEquals(50_000L, repository.positionFor("v1"))
    }

    private companion object {
        val testVideo = Video(
            id = "v1",
            title = "Test video",
            description = "",
            thumbnailUrl = "https://example.com/t.jpg",
            streamingUrl = "https://example.com/s.m3u8",
            streamingType = StreamingType.HLS,
            durationMs = 120_000L,
            category = "Animation",
            releaseDate = "2025-01-01",
            viewCount = 1L,
        )
    }
}
