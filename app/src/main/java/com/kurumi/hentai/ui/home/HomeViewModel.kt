package com.kurumi.hentai.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.preferences.UserPreferences
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.HistoryItem
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.data.repository.HistoryRepository
import com.kurumi.hentai.data.repository.VideoRepository
import com.kurumi.hentai.core.util.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val feed: Feed = Feed.LATEST,
    val category: String? = null,
    val categories: List<String> = emptyList(),
    val videos: List<Video> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = true,
    val isInitialLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
)

class HomeViewModel(
    private val repository: VideoRepository,
    private val preferences: UserPreferences,
    private val history: HistoryRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _heroVideos = MutableStateFlow<List<Video>>(emptyList())

    /** Latest titles for the carousel. Tabs never clear it; the latest page seeds it on launch. */
    val heroVideos: StateFlow<List<Video>> = _heroVideos.asStateFlow()

    /** Unfinished videos from local history. */
    val continueWatching: StateFlow<List<HistoryItem>> = history.history
        .map { rows -> rows.filter { it.positionMs > 0L && it.progressFraction < 0.95f }.take(12) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private var loadJob: Job? = null
    private var categoriesLoaded = false
    private var generation = 0

    init {
        loadFeed(reset = true)
        viewModelScope.launch {
            preferences.settings
                .map { it.catalog }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    categoriesLoaded = false
                    loadFeed(reset = true)
                    loadHero()
                }
        }
    }

    fun selectFeed(feed: Feed) {
        val current = _state.value
        if (feed == current.feed && current.category == null) return
        // Feed tabs clear a genre filter; the genre tab takes over otherwise.
        _state.update { it.copy(feed = feed, category = null) }
        loadFeed(reset = true)
    }

    fun selectCategory(category: String?) {
        if (category == _state.value.category) return
        _state.update { it.copy(category = category) }
        loadFeed(reset = true)
    }

    fun retry() {
        loadFeed(reset = true)
        if (_heroVideos.value.isEmpty()) loadHero()
    }

    fun loadMore() {
        val current = _state.value
        if (current.isInitialLoading || current.isLoadingMore || !current.hasMore) return
        val requestGeneration = generation
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            repository.feed(current.feed, current.category, current.page + 1, PAGE_SIZE)
                .onSuccess { page ->
                    if (requestGeneration != generation) return@onSuccess
                    _state.update { state ->
                        val known = state.videos.mapTo(HashSet()) { it.id }
                        state.copy(
                            videos = state.videos + page.items.filter { known.add(it.id) },
                            page = page.page,
                            hasMore = page.hasMore,
                            isLoadingMore = false,
                        )
                    }
                }
                .onFailure { error ->
                    if (requestGeneration != generation) return@onFailure
                    _state.update { it.copy(isLoadingMore = false, loadMoreError = error.userMessage()) }
                }
        }
    }

    private fun loadHero() {
        viewModelScope.launch {
            repository.feed(Feed.LATEST, category = null, page = 1, pageSize = HERO_LIMIT)
                .onSuccess { page -> _heroVideos.value = page.items.take(HERO_LIMIT) }
        }
    }

    private fun loadFeed(reset: Boolean) {
        loadJob?.cancel()
        val requestGeneration = ++generation
        loadJob = viewModelScope.launch {
            val snapshot = _state.value
            _state.update {
                it.copy(
                    isInitialLoading = reset,
                    isLoadingMore = false,
                    error = null,
                    loadMoreError = null,
                )
            }
            repository.feed(snapshot.feed, snapshot.category, page = 1, pageSize = PAGE_SIZE)
                .onSuccess { page ->
                    if (requestGeneration != generation) return@onSuccess
                    _state.update {
                        it.copy(
                            videos = page.items,
                            page = page.page,
                            hasMore = page.hasMore,
                            isInitialLoading = false,
                        )
                    }
                    // The unfiltered latest page also feeds the hero, so launch makes one
                    // catalogue request instead of two identical ones.
                    if (snapshot.feed == Feed.LATEST && snapshot.category == null) {
                        val latest = page.items.take(HERO_LIMIT)
                        if (latest != _heroVideos.value) _heroVideos.value = latest
                    }
                }
                .onFailure { error ->
                    if (requestGeneration != generation) return@onFailure
                    _state.update { it.copy(isInitialLoading = false, error = error.userMessage()) }
                }

            if (!categoriesLoaded) {
                repository.categories().onSuccess { list ->
                    categoriesLoaded = true
                    _state.update {
                        it.copy(
                            categories = list
                                .map(Category::name)
                                .sortedWith(String.CASE_INSENSITIVE_ORDER),
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val PAGE_SIZE = 12
        private const val HERO_LIMIT = 5

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    repository = ServiceLocator.videoRepository,
                    preferences = ServiceLocator.preferences,
                    history = ServiceLocator.historyRepository,
                )
            }
        }
    }
}
