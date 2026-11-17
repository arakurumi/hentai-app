package com.kurumi.hentai.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurumi.hentai.ui.components.EmptyPane
import com.kurumi.hentai.ui.components.IncognitoBanner
import com.kurumi.hentai.ui.components.LibraryLayout
import com.kurumi.hentai.ui.components.ScreenHeader
import com.kurumi.hentai.ui.components.VideoCard
import com.kurumi.hentai.ui.components.fullSpanItem

@Composable
fun FavoritesScreen(
    onVideoClick: (String) -> Unit,
    viewModel: FavoritesViewModel = viewModel(factory = FavoritesViewModel.Factory),
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val showCount = !incognito && favorites.isNotEmpty()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = LibraryLayout.ScreenInset,
            end = LibraryLayout.ScreenInset,
            top = LibraryLayout.HeaderTop,
            bottom = LibraryLayout.BottomInset,
        ),
        horizontalArrangement = Arrangement.spacedBy(LibraryLayout.ColumnGap),
        verticalArrangement = Arrangement.spacedBy(LibraryLayout.RowGap),
    ) {
        fullSpanItem(key = "title") {
            ScreenHeader(
                title = "Favorites",
                subtitle = if (showCount) "${favorites.size} saved" else null,
                action = {
                    if (showCount) {
                        TextButton(onClick = { confirmClear = true }) {
                            Text("Clear", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
            )
        }

        if (incognito) {
            fullSpanItem(key = "incognito") {
                IncognitoBanner("Favorites are hidden while anonymous mode is on.")
            }
            fullSpanItem(key = "empty") {
                EmptyPane(
                    title = "Anonymous mode is on",
                    message = "Favorites are hidden while anonymous mode is enabled. Turn it off in Settings to see your saved videos.",
                )
            }
        } else if (favorites.isEmpty()) {
            fullSpanItem(key = "empty") {
                EmptyPane(
                    title = "No favorites yet",
                    message = "Open a video and tap the heart to keep it here. Favorites are stored on this device.",
                )
            }
        } else {
            items(items = favorites, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onVideoClick(video.id) },
                    onRemove = { viewModel.remove(video.id) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Clear favorites?") },
            text = {
                Text(
                    text = "All saved videos will be removed from this device.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearAll()
                }) { Text("Clear", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}
