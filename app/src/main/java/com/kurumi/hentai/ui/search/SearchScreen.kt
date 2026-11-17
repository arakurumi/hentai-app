package com.kurumi.hentai.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurumi.hentai.ui.components.EmptyPane
import com.kurumi.hentai.ui.components.ErrorPane
import com.kurumi.hentai.ui.components.LibraryLayout
import com.kurumi.hentai.ui.components.ScreenHeader
import com.kurumi.hentai.ui.components.videoItems
import com.kurumi.hentai.ui.components.videoSkeletons
import com.kurumi.hentai.ui.icons.HentaiIcons

@Composable
fun SearchScreen(
    onVideoClick: (String) -> Unit,
    viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Search",
            modifier = Modifier.padding(
                start = LibraryLayout.ScreenInset,
                end = LibraryLayout.ScreenInset,
                top = LibraryLayout.HeaderTop,
            ),
        )

        TextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Search videos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = HentaiIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = if (state.query.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(
                            imageVector = HentaiIcons.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LibraryLayout.ScreenInset,
                    end = LibraryLayout.ScreenInset,
                    top = LibraryLayout.HeaderGap,
                ),
        )

        Box(Modifier.weight(1f).padding(top = LibraryLayout.HeaderGap)) {
            when {
                state.query.isBlank() -> EmptyPane(
                    title = "Find something to watch",
                    message = "Search by title. Results update as you type.",
                )

                state.isLoading -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = LibraryLayout.ScreenInset,
                        end = LibraryLayout.ScreenInset,
                        bottom = LibraryLayout.BottomInset,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(LibraryLayout.ColumnGap),
                    verticalArrangement = Arrangement.spacedBy(LibraryLayout.RowGap),
                ) {
                    videoSkeletons(count = 6)
                }

                state.error != null -> ErrorPane(message = state.error.orEmpty(), onRetry = viewModel::retry)

                state.results.isEmpty() && state.hasSearched -> EmptyPane(
                    title = "No results",
                    message = "Nothing matched \"${state.query.trim()}\". Try a different title.",
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = LibraryLayout.ScreenInset,
                        end = LibraryLayout.ScreenInset,
                        bottom = LibraryLayout.BottomInset,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(LibraryLayout.ColumnGap),
                    verticalArrangement = Arrangement.spacedBy(LibraryLayout.RowGap),
                ) {
                    videoItems(state.results) { video -> onVideoClick(video.id) }
                }
            }
        }
    }
}
