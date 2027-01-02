package com.zora.sports

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val transition = rememberInfiniteTransition(label = "zora_skeleton_motion")
    val progress by transition.animateFloat(
        initialValue = -0.65f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "zora_skeleton_sweep"
    )

    val dark = !ZoraThemeColors.isLight && !ZoraThemeColors.isNeoBrutalism
    val base = if (dark) Color(0xFF172B3E) else Color(0xFFE7EDF2)
    val surface = if (dark) Color(0xFF102337) else Color(0xFFF8FAFC)
    val glow = if (dark) Color(0xFF38536B) else Color(0xFFFFFFFF)
    val shimmer = Brush.linearGradient(
        colors = listOf(base, glow.copy(alpha = 0.78f), ZoraThemeColors.accent.copy(alpha = 0.22f), base),
        start = androidx.compose.ui.geometry.Offset(progress * 760f, 0f),
        end = androidx.compose.ui.geometry.Offset(progress * 760f + 360f, 220f)
    )

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(Modifier.width(74.dp).height(7.dp).clip(CircleShape).background(shimmer))
            Box(Modifier.width(42.dp).height(7.dp).clip(CircleShape).background(base))
        }

        repeat(rows) { index ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(cardHeight.coerceAtLeast(68.dp))
                    .clip(RoundedCornerShape(19.dp))
                    .background(surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size((cardHeight - 25.dp).coerceIn(38.dp, 54.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmer)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier.fillMaxWidth(if (index % 2 == 0) 0.66f else 0.48f)
                            .height(8.dp).clip(CircleShape).background(shimmer)
                    )
                    Box(
                        Modifier.fillMaxWidth(if (index % 3 == 0) 0.92f else 0.78f)
                            .height(13.dp).clip(RoundedCornerShape(5.dp)).background(shimmer)
                    )
                    Box(
                        Modifier.fillMaxWidth(0.42f).height(7.dp)
                            .clip(CircleShape).background(base)
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.End
                ) {
                    Box(Modifier.width(35.dp).height(8.dp).clip(CircleShape).background(base))
                    Box(Modifier.width(47.dp).height(19.dp)
                        .clip(RoundedCornerShape(7.dp)).background(shimmer))
                }
            }
        }
        Spacer(Modifier.height(1.dp))
    }
}
