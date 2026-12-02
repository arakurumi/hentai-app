package com.kurumi.hentai.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurumi.hentai.R
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.HistoryItem
import com.kurumi.hentai.domain.model.toVideoStub
import com.kurumi.hentai.ui.components.EmptyPane
import com.kurumi.hentai.ui.components.ErrorPane
import com.kurumi.hentai.ui.components.HomeHeroSkeleton
import com.kurumi.hentai.ui.components.PagingFooter
import com.kurumi.hentai.ui.components.VideoCard
import com.kurumi.hentai.ui.components.fullSpanItem
import com.kurumi.hentai.ui.components.videoItems
import com.kurumi.hentai.ui.components.videoSkeletons
import com.kurumi.hentai.ui.icons.HentaiIcons
import com.kurumi.hentai.core.util.toTitleCaseWords

@Composable
fun HomeScreen(
    onVideoClick: (String) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val heroVideos by viewModel.heroVideos.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    val topInset = WindowInsets.statusBars.getTop(LocalDensity.current)

    val shouldLoadMore by remember {
        derivedStateOf {
            val layout = gridState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= layout.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMore) {
        if (shouldLoadMore && state.hasMore && !state.isInitialLoading) viewModel.loadMore()
    }

    // The active hero slide tints the whole page, not just the card.
    val initialAmbient = MaterialTheme.colorScheme.primary
    var ambientTarget by remember { mutableStateOf(initialAmbient) }
    val ambient by animateColorAsState(
        targetValue = ambientTarget,
        animationSpec = tween(durationMillis = 650),
        label = "homeAmbient",
    )

    // Offline or a failed catalogue request leaves nothing to browse, so the tabs stay hidden
    // and the error pane is the whole page.
    val loadFailed = state.error != null && state.videos.isEmpty()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to ambient.copy(alpha = 0.34f),
                    0.30f to ambient.copy(alpha = 0.12f),
                    0.62f to Color.Transparent,
                ),
            ),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = with(LocalDensity.current) { topInset.toDp() } + 6.dp,
            bottom = 28.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        fullSpanItem(key = "header") {
            HomeHeader()
        }

        if (heroVideos.isNotEmpty()) {
            fullSpanItem(key = "hero") {
                HomeHero(
                    videos = heroVideos,
                    onVideoClick = onVideoClick,
                    onAmbientChange = { ambientTarget = it },
                )
            }
        } else if (state.isInitialLoading) {
            fullSpanItem(key = "hero-skeleton") { HomeHeroSkeleton() }
        }

        if (!loadFailed) {
            fullSpanItem(key = "tabs") {
                BrowseTabs(
                    feed = state.feed,
                    category = state.category,
                    genres = state.categories,
                    onFeed = viewModel::selectFeed,
                    onGenre = viewModel::selectCategory,
                )
            }
        }

        when {
            state.isInitialLoading -> videoSkeletons(count = 6)

            loadFailed -> fullSpanItem(key = "error") {
                ErrorPane(message = state.error.orEmpty(), onRetry = viewModel::retry)
            }

            state.videos.isEmpty() -> fullSpanItem(key = "empty") {
                val category = state.category
                EmptyPane(
                    title = stringResource(R.string.home_empty_title),
                    message = if (category != null) {
                        stringResource(R.string.home_empty_category, category)
                    } else {
                        stringResource(R.string.home_empty_section)
                    },
                )
            }

            else -> {
                if (continueWatching.isNotEmpty()) {
                    fullSpanItem(key = "continue-header") {
                        SectionHeader(title = stringResource(R.string.home_continue_watching))
                    }
                    fullSpanItem(key = "continue") {
                        ContinueWatchingRow(items = continueWatching, onVideoClick = onVideoClick)
                    }
                }
                videoItems(state.videos) { video -> onVideoClick(video.id) }
            }
        }

        if (state.videos.isNotEmpty() && (state.hasMore || state.isLoadingMore || state.loadMoreError != null)) {
            fullSpanItem(key = "paging") {
                PagingFooter(
                    loading = state.isLoadingMore,
                    error = state.loadMoreError,
                    onRetry = viewModel::loadMore,
                )
            }
        }
    }
}

@Composable
private fun HomeHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand_logo),
            contentDescription = null,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.2.sp),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/**
 * Netflix-style browse tabs. The genre entry opens a dropdown and takes over the
 * selection until a feed tab is tapped again.
 */
@Composable
private fun BrowseTabs(
    feed: Feed,
    category: String?,
    genres: List<String>,
    onFeed: (Feed) -> Unit,
    onGenre: (String?) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .widthIn(min = maxWidth),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Feed.entries.forEach { entry ->
                BrowseTab(
                    label = stringResource(entry.labelRes()),
                    selected = category == null && feed == entry,
                    onClick = { onFeed(entry) },
                )
            }
            GenreTab(
                selectedGenre = category,
                genres = genres,
                onSelect = onGenre,
            )
        }
    }
}

@Composable
private fun BrowseTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val color by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 220),
        label = "tabColor",
    )
    val underlineWidth by animateDpAsState(
        targetValue = if (selected) 18.dp else 6.dp,
        animationSpec = tween(durationMillis = 220),
        label = "tabWidth",
    )
    val underlineAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "tabAlpha",
    )

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = color,
            maxLines = 1,
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .height(3.dp)
                .width(underlineWidth)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = underlineAlpha)),
        )
    }
}

@Composable
private fun GenreTab(
    selectedGenre: String?,
    genres: List<String>,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = selectedGenre != null
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 220),
        label = "genreColor",
    )
    val underlineWidth by animateDpAsState(
        targetValue = if (selected) 18.dp else 6.dp,
        animationSpec = tween(durationMillis = 220),
        label = "genreWidth",
    )
    val underlineAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "genreAlpha",
    )

    Box {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 7.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = selectedGenre?.toTitleCaseWords() ?: stringResource(R.string.home_genre),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp),
                )
                Icon(
                    imageVector = HentaiIcons.ChevronDown,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .height(3.dp)
                    .width(underlineWidth)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = underlineAlpha)),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 420.dp).widthIn(min = 210.dp),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_all_genres)) },
                trailingIcon = if (!selected) {
                    { Icon(HentaiIcons.Check, contentDescription = null) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            genres.forEach { genre ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = genre.toTitleCaseWords(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = if (genre == selectedGenre) {
                        { Icon(HentaiIcons.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(genre)
                    },
                )
            }
        }
    }
}

@StringRes
private fun Feed.labelRes(): Int = when (this) {
    Feed.LATEST -> R.string.feed_latest
    Feed.POPULAR -> R.string.feed_popular
    Feed.TRENDING -> R.string.feed_trending
}

@Composable
private fun ContinueWatchingRow(items: List<HistoryItem>, onVideoClick: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items = items, key = { it.videoId }) { item ->
            VideoCard(
                video = item.toVideoStub(),
                onClick = { onVideoClick(item.videoId) },
                progress = item.progressFraction,
                modifier = Modifier.width(208.dp),
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
