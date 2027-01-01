package com.zora.sports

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

@Composable
fun ZoraSkeletonLoading(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    cardHeight: Dp = 76.dp
) {
    val transition = rememberInfiniteTransition(label = "zora_skeleton")
    val shift by transition.animateFloat(
        initialValue = -700f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250),
            repeatMode = RepeatMode.Restart
        ),
        label = "zora_skeleton_shimmer"
    )
    val base = Color(0xFF8995A8).copy(alpha = 0.13f)
    val highlight = Color(0xFFB9C8DD).copy(alpha = 0.24f)
    val shimmer = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, 0f),
        end = Offset(shift + 420f, 0f)
    )

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.fillMaxWidth(0.42f).height(17.dp).clip(RoundedCornerShape(7.dp)).background(shimmer))
        repeat(rows) { index ->
            Row(
                Modifier.fillMaxWidth().height(cardHeight).clip(RoundedCornerShape(16.dp))
                    .background(base).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(shimmer))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(if (index % 2 == 0) 0.76f else 0.58f).height(13.dp)
                        .clip(RoundedCornerShape(6.dp)).background(shimmer))
                    Box(Modifier.fillMaxWidth(0.94f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(shimmer))
                    Box(Modifier.fillMaxWidth(0.48f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(shimmer))
                }
            }
        }
    }
}
