package com.kurumi.hentai.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.data.repository.VideoRepository
import com.kurumi.hentai.core.util.userMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<Video> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(private val repository: VideoRepository) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private val queryInput = MutableStateFlow("")
    private val retryTick = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(
                queryInput.debounce(SEARCH_DEBOUNCE_MS).distinctUntilChanged(),
                retryTick,
            ) { query, _ -> query.trim() }
                .collectLatest { query ->
                    _state.update { it.copy(error = null) }

                    if (query.isEmpty()) {
                        _state.update { it.copy(results = emptyList(), isLoading = false, hasSearched = false) }
                        return@collectLatest
                    }

                    _state.update { it.copy(isLoading = true, hasSearched = true) }
                    repository.search(query, category = null, page = 1, pageSize = RESULT_LIMIT)
                        .onSuccess { page ->
                            _state.update { it.copy(results = page.items, isLoading = false) }
                        }
                        .onFailure { error ->
                            _state.update { it.copy(isLoading = false, error = error.userMessage()) }
                        }
                }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
        queryInput.value = value
    }

    fun retry() {
        retryTick.value += 1
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 320L
        private const val RESULT_LIMIT = 40

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SearchViewModel(ServiceLocator.videoRepository) }
        }
    }
}
