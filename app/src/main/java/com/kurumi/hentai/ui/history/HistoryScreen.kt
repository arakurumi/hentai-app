package com.kurumi.hentai.ui.history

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
import com.kurumi.hentai.domain.model.toVideoStub
import com.kurumi.hentai.ui.components.EmptyPane
import com.kurumi.hentai.ui.components.IncognitoBanner
import com.kurumi.hentai.ui.components.LibraryLayout
import com.kurumi.hentai.ui.components.ScreenHeader
import com.kurumi.hentai.ui.components.VideoCard
import com.kurumi.hentai.ui.components.fullSpanItem

@Composable
fun HistoryScreen(
    onVideoClick: (String) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val incognito by viewModel.incognito.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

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
                title = "History",
                subtitle = if (history.isNotEmpty()) "${history.size} watched" else null,
                action = {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = true }) {
                            Text("Clear", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
            )
        }

        if (incognito) {
            fullSpanItem(key = "incognito") {
                IncognitoBanner("Watch history is not saved while anonymous mode is on.")
            }
        }

        if (history.isEmpty()) {
            fullSpanItem(key = "empty") {
                EmptyPane(
                    title = if (incognito) "Anonymous mode is on" else "No watch history",
                    message = if (incognito) {
                        "Watch history is not saved while anonymous mode is enabled. Turn it off in Settings to keep your progress."
                    } else {
                        "Videos you play show up here with your progress, so you can pick up where you left off."
                    },
                )
            }
        } else {
            items(items = history, key = { it.videoId }) { item ->
                VideoCard(
                    video = item.toVideoStub(),
                    onClick = { onVideoClick(item.videoId) },
                    progress = item.progressFraction,
                    onRemove = { viewModel.remove(item.videoId) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Clear watch history?") },
            text = {
                Text(
                    text = "Saved playback positions will be removed from this device.",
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
