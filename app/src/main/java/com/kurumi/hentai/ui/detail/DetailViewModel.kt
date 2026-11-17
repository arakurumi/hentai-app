package com.kurumi.hentai.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.ui.player.ResumePolicy
import com.kurumi.hentai.data.repository.FavoritesRepository
import com.kurumi.hentai.data.repository.HistoryRepository
import com.kurumi.hentai.data.repository.VideoRepository
import com.kurumi.hentai.core.util.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val video: Video? = null,
    val related: List<Video> = emptyList(),
    val isFavorite: Boolean = false,
    val resumePositionMs: Long = 0L,
    val isLoading: Boolean = true,
    val error: String? = null,
)

class DetailViewModel(
    private val videoId: String,
    private val repository: VideoRepository,
    private val favorites: FavoritesRepository,
    private val history: HistoryRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            favorites.observeIsFavorite(videoId).collect { isFavorite ->
                _state.update { it.copy(isFavorite = isFavorite) }
            }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            repository.video(videoId)
                .onSuccess { video ->
                    _state.update { it.copy(video = video, isLoading = false) }

                    launch {
                        val saved = runCatching { history.positionFor(videoId) }.getOrNull()
                        _state.update {
                            it.copy(resumePositionMs = ResumePolicy.startPosition(saved, video.durationMs))
                        }
                    }

                    launch {
                        repository.feed(Feed.TRENDING, video.category, page = 1, pageSize = 8)
                            .onSuccess { page ->
                                _state.update { current ->
                                    current.copy(
                                        related = page.items.filter { it.id != video.id }.take(8),
                                    )
                                }
                            }
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(isLoading = false, error = error.userMessage()) }
                }
        }
    }

    fun toggleFavorite() {
        val video = _state.value.video ?: return
        viewModelScope.launch { favorites.toggle(video) }
    }

    companion object {
        fun factory(videoId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DetailViewModel(
                    videoId = videoId,
                    repository = ServiceLocator.videoRepository,
                    favorites = ServiceLocator.favoritesRepository,
                    history = ServiceLocator.historyRepository,
                )
            }
        }
    }
}
