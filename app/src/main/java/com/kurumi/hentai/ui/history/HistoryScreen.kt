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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurumi.hentai.R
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
                title = stringResource(R.string.history_title),
                subtitle = if (history.isNotEmpty()) {
                    pluralStringResource(R.plurals.history_watched, history.size, history.size)
                } else {
                    null
                },
                action = {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = true }) {
                            Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
            )
        }

        if (incognito) {
            fullSpanItem(key = "incognito") {
                IncognitoBanner(stringResource(R.string.history_banner_anonymous))
            }
        }

        if (history.isEmpty()) {
            fullSpanItem(key = "empty") {
                EmptyPane(
                    title = if (incognito) {
                        stringResource(R.string.state_anonymous_mode_title)
                    } else {
                        stringResource(R.string.history_empty_title)
                    },
                    message = if (incognito) {
                        stringResource(R.string.history_empty_anonymous)
                    } else {
                        stringResource(R.string.history_empty)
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
            title = { Text(stringResource(R.string.history_clear_title)) },
            text = {
                Text(
                    text = stringResource(R.string.history_clear_message),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearAll()
                }) { Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
