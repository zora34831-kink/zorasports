package com.zora.sports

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable

@Composable
fun ZoraSkeletonLoading(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    cardHeight: Dp = 76.dp
) {
    val dark = !ZoraThemeColors.isLight && !ZoraThemeColors.isNeoBrutalism
    val base = if (dark) Color(0xFF1A2B3B) else Color(0xFFE6EDF2)
    val raised = if (dark) Color(0xFF24394B) else Color(0xFFF4F7FA)
    val accent = if (dark) Color(0xFF38566D) else Color(0xFFD7E5EC)

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(Modifier.width(66.dp).height(6.dp).clip(CircleShape).background(accent))
            Box(Modifier.width(38.dp).height(6.dp).clip(CircleShape).background(base))
        }
        repeat(rows.coerceIn(1, 4)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(cardHeight.coerceAtLeast(68.dp))
                    .clip(RoundedCornerShape(17.dp))
                    .background(raised)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(43.dp).clip(RoundedCornerShape(13.dp)).background(base)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.fillMaxWidth(0.54f).height(7.dp).clip(CircleShape).background(accent))
                    Box(Modifier.fillMaxWidth(0.88f).height(12.dp).clip(RoundedCornerShape(5.dp)).background(base))
                    Box(Modifier.fillMaxWidth(0.38f).height(6.dp).clip(CircleShape).background(accent))
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.End
                ) {
                    Box(Modifier.width(34.dp).height(7.dp).clip(CircleShape).background(accent))
                    Box(Modifier.width(43.dp).height(17.dp).clip(RoundedCornerShape(6.dp)).background(base))
                }
            }
        }
        Spacer(Modifier.height(1.dp))
    }
}
