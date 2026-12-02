package com.kurumi.hentai.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kurumi.hentai.R
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.ui.components.DetailSkeleton
import com.kurumi.hentai.ui.components.ErrorPane
import com.kurumi.hentai.ui.components.OverlayTag
import com.kurumi.hentai.ui.components.VideoCard
import com.kurumi.hentai.ui.icons.HentaiIcons
import com.kurumi.hentai.core.util.formatDuration
import com.kurumi.hentai.core.util.formatReleaseDate
import com.kurumi.hentai.core.util.formatViewCount

@Composable
fun DetailScreen(
    videoId: String,
    onBack: () -> Unit,
    onPlay: (Video, Long) -> Unit,
    onVideoClick: (String) -> Unit,
    viewModel: DetailViewModel = viewModel(factory = DetailViewModel.factory(videoId)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)

    val video = state.video
    when {
        video == null && state.isLoading -> Box(Modifier.fillMaxSize()) {
            DetailSkeleton()
            TopBackButton(onBack, Modifier.statusBarsPadding())
        }

        video == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBackButton(onBack)
            ErrorPane(message = state.error.orEmpty(), onRetry = viewModel::load)
        }

        else -> DetailContent(
            video = video,
            related = state.related,
            isFavorite = state.isFavorite,
            resumePositionMs = state.resumePositionMs,
            onBack = onBack,
            onPlay = { onPlay(video, state.resumePositionMs) },
            onToggleFavorite = viewModel::toggleFavorite,
            onVideoClick = onVideoClick,
        )
    }
}

@Composable
private fun DetailContent(
    video: Video,
    related: List<Video>,
    isFavorite: Boolean,
    resumePositionMs: Long,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onVideoClick: (String) -> Unit,
) {
    val context = LocalContext.current
    val thumbnail = remember(context, video.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(video.thumbnailUrl)
            .crossfade(true)
            .build()
    }

    LazyColumn(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        item(key = "backdrop") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                AsyncImage(
                    model = thumbnail,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Slim scrim so the flat controls stay readable over bright stills.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(4.dp),
                ) {
                    OverlayIconButton(
                        icon = HentaiIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(4.dp),
                ) {
                    OverlayIconButton(
                        icon = if (isFavorite) HentaiIcons.HeartFilled else HentaiIcons.Heart,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.detail_remove_from_favorites else R.string.detail_add_to_favorites,
                        ),
                        onClick = onToggleFavorite,
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                    )
                }

                // Resolution and duration live on the thumbnail, matching the home cards.
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    video.bestQualityLabel?.let { OverlayTag(text = it) }
                    if (video.durationMs > 0L) {
                        OverlayTag(text = formatDuration(video.durationMs))
                    }
                }
            }
        }

        item(key = "info") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                val meta = metaLine(video)
                if (meta.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(HentaiIcons.Play, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (resumePositionMs > 0L) {
                            stringResource(R.string.detail_resume_from, formatDuration(resumePositionMs))
                        } else {
                            stringResource(R.string.action_play)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (video.description.isNotBlank()) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = video.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (video.releaseDate.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.detail_published, formatReleaseDate(video.releaseDate)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }

        if (related.isNotEmpty()) {
            item(key = "related") {
                Column(modifier = Modifier.padding(bottom = 28.dp)) {
                    Text(
                        text = stringResource(R.string.detail_more_like_this),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items = related, key = { it.id }) { item ->
                            VideoCard(
                                video = item,
                                onClick = { onVideoClick(item.id) },
                                modifier = Modifier.width(156.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun metaLine(video: Video): String {
    val views = if (video.viewCount > 0L) {
        pluralStringResource(
            R.plurals.video_views,
            video.viewCount.toInt(),
            formatViewCount(video.viewCount),
        )
    } else {
        null
    }
    return listOfNotNull(video.category.takeIf { it.isNotBlank() }, views).joinToString("  ·  ")
}

@Composable
private fun TopBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier.padding(4.dp)) {
        Icon(
            HentaiIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            tint = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** Flat 38dp control, matching the player's overlay buttons. */
@Composable
private fun OverlayIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(38.dp)) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(21.dp))
    }
}
