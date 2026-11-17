package com.kurumi.hentai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Shared moving highlight for every skeleton placeholder. */
@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shift by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1_800f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonShift",
    )
    return Brush.linearGradient(
        colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.09f),
            Color.Transparent,
        ),
        start = Offset(shift - 500f, 0f),
        end = Offset(shift + 200f, 500f),
    )
}

@Composable
fun SkeletonBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .background(brush),
    )
}

/** Mirrors [VideoCard]: 16:9 thumbnail with two corner chips, two title lines, one meta line. */
@Composable
fun VideoCardSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            SkeletonBox(brush, Modifier.fillMaxSize(), RoundedCornerShape(10.dp))
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SkeletonBox(brush, Modifier.size(width = 30.dp, height = 13.dp), RoundedCornerShape(4.dp))
                SkeletonBox(brush, Modifier.size(width = 42.dp, height = 13.dp), RoundedCornerShape(4.dp))
            }
        }

        Spacer(Modifier.height(7.dp))
        SkeletonBox(brush, Modifier.fillMaxWidth(0.94f).height(11.dp), RoundedCornerShape(4.dp))
        Spacer(Modifier.height(6.dp))
        SkeletonBox(brush, Modifier.fillMaxWidth(0.62f).height(11.dp), RoundedCornerShape(4.dp))
        Spacer(Modifier.height(6.dp))
        SkeletonBox(brush, Modifier.width(64.dp).height(9.dp), RoundedCornerShape(4.dp))
    }
}

/** Mirrors the hero card: 16:9 rounded surface and the pager dots underneath. */
@Composable
fun HomeHeroSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(modifier.fillMaxWidth()) {
        SkeletonBox(
            brush,
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            RoundedCornerShape(20.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(5) { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (index == 0) 18.dp else 6.dp, 6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
        }
    }
}

/** Mirrors the detail screen: 16:9 backdrop, title, meta, play button, copy and date. */
@Composable
fun DetailSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(modifier.fillMaxSize()) {
        SkeletonBox(
            brush,
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            RoundedCornerShape(0.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            SkeletonBox(brush, Modifier.fillMaxWidth(0.72f).height(22.dp), RoundedCornerShape(5.dp))
            Spacer(Modifier.height(9.dp))
            SkeletonBox(brush, Modifier.width(120.dp).height(12.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.height(18.dp))
            SkeletonBox(brush, Modifier.fillMaxWidth().height(48.dp), RoundedCornerShape(12.dp))
            Spacer(Modifier.height(20.dp))
            repeat(3) { index ->
                SkeletonBox(
                    brush,
                    Modifier
                        .fillMaxWidth(if (index == 2) 0.62f else 1f)
                        .height(11.dp),
                    RoundedCornerShape(4.dp),
                )
                Spacer(Modifier.height(7.dp))
            }
            Spacer(Modifier.height(9.dp))
            SkeletonBox(brush, Modifier.width(96.dp).height(9.dp), RoundedCornerShape(4.dp))
        }
    }
}

/** Six card placeholders that drop into a two-column grid. */
fun LazyGridScope.videoSkeletons(count: Int = 6) {
    repeat(count) { index ->
        item(key = "skeleton-$index") {
            VideoCardSkeleton(Modifier.animateItem())
        }
    }
}
