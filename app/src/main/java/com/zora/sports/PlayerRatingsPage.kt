package com.zora.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun PlayerRatingsPage(modifier: Modifier = Modifier, onBack: () -> Unit) {
    var matches by remember { mutableStateOf<List<FixtureItem>>(emptyList()) }
    var selectedMatch by remember { mutableStateOf<FixtureItem?>(null) }
    var ratings by remember { mutableStateOf<List<PlayerMatchRating>>(emptyList()) }
    var loadingMatches by remember { mutableStateOf(true) }
    var loadingRatings by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) {
        loadingMatches = true
        error = null
        try {
            matches = FootballRepository.getTodayMatches().filter {
                it.fixture?.status?.short in setOf("1H", "HT", "2H", "ET", "BT", "P", "LIVE", "FT", "AET", "PEN")
            }
            val currentId = selectedMatch?.fixture?.id
            selectedMatch = matches.firstOrNull { it.fixture?.id == currentId } ?: matches.firstOrNull()
            if (selectedMatch == null) ratings = emptyList()
        } catch (e: Exception) {
            error = e.message ?: "Gagal mengambil pertandingan."
        } finally {
            loadingMatches = false
        }
    }

    LaunchedEffect(selectedMatch?.fixture?.id) {
        val fixtureId = selectedMatch?.fixture?.id ?: return@LaunchedEffect
        loadingRatings = true
        error = null
        try {
            ratings = FootballRepository_getFixturePlayerRatings(fixtureId)
            if (ratings.isEmpty()) error = "Rating belum diterbitkan oleh penyedia data untuk pertandingan ini."
        } catch (e: Exception) {
            ratings = emptyList()
            error = e.message ?: "Rating pemain belum dapat dimuat."
        } finally {
            loadingRatings = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(ZoraThemeColors.background)
            .padding(horizontal = 17.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onBack, color = ZoraThemeColors.panel, shape = RoundedCornerShape(11.dp)) {
                Text("‹", color = ZoraThemeColors.accent, fontSize = 28.sp,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 1.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("PERFORMA PERTANDINGAN", color = ZoraThemeColors.accent,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Rating Pemain", color = ZoraThemeColors.text,
                    fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
            IconButton(onClick = { refresh++ }) {
                Icon(Icons.Default.Refresh, contentDescription = "Muat ulang", tint = ZoraThemeColors.muted)
            }
        }

        Text("Nilai dari penyedia statistik pertandingan, skala 0–10.",
            color = ZoraThemeColors.muted, fontSize = 11.sp)

        when {
            loadingMatches -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ZoraThemeColors.accent, strokeWidth = 2.dp)
            }
            matches.isEmpty() -> Text("Belum ada pertandingan yang menyediakan data pemain hari ini.",
                color = ZoraThemeColors.muted, fontSize = 12.sp)
            else -> {
                Text("PILIH PERTANDINGAN", color = ZoraThemeColors.muted,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 174.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(matches, key = { it.fixture?.id ?: it.hashCode() }) { match ->
                        val active = selectedMatch?.fixture?.id == match.fixture?.id
                        val home = match.teams?.home?.name ?: "Home"
                        val away = match.teams?.away?.name ?: "Away"
                        Surface(
                            onClick = { selectedMatch = match },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ZoraThemeColors.panelLight else ZoraThemeColors.panel,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, if (active) ZoraThemeColors.accent.copy(alpha = .7f) else ZoraThemeColors.border
                            )
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(match.league?.name ?: "Kompetisi", color = ZoraThemeColors.muted, fontSize = 8.sp)
                                    Text("$home  vs  $away", color = ZoraThemeColors.text,
                                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${match.goals?.home ?: "–"} : ${match.goals?.away ?: "–"}",
                                    color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = ZoraThemeColors.border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PENILAIAN PEMAIN", color = ZoraThemeColors.text,
                fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (ratings.isNotEmpty()) Text("${ratings.size} PEMAIN", color = ZoraThemeColors.muted,
                fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }

        when {
            loadingRatings -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ZoraThemeColors.accent, strokeWidth = 2.dp)
            }
            error != null -> Column(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(ZoraThemeColors.panel).border(1.dp, ZoraThemeColors.border, RoundedCornerShape(14.dp))
                    .padding(17.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("DATA RATING BELUM TERSEDIA", color = ZoraThemeColors.text,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(error.orEmpty(), color = ZoraThemeColors.muted, fontSize = 10.sp)
                TextButton(onClick = { refresh++ }) { Text("COBA LAGI", color = ZoraThemeColors.accent) }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(ratings, key = { "${it.playerId ?: it.playerName}-${it.teamName}" }) { player ->
                    PlayerRatingRow(player)
                }
                item {
                    Text("Rating berasal dari penyedia statistik dan dapat berubah saat data diperbarui.",
                        color = ZoraThemeColors.muted, fontSize = 9.sp, lineHeight = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun PlayerRatingRow(player: PlayerMatchRating) {
    val rating = player.rating
    val ratingColor = when {
        rating == null -> ZoraThemeColors.muted
        rating >= 8.0 -> Color(0xFF54C7A5)
        rating >= 7.0 -> ZoraThemeColors.accent
        rating >= 6.0 -> Color(0xFFE6B65C)
        else -> Color(0xFFE18A8A)
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(ZoraThemeColors.panel)
            .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(model = player.photo, contentDescription = player.playerName,
            modifier = Modifier.size(39.dp).clip(CircleShape).background(ZoraThemeColors.panelLight),
            contentScale = ContentScale.Crop)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(player.playerName, color = ZoraThemeColors.text, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${player.teamName}  •  ${player.position ?: "Pemain"}  •  ${player.minutes}'",
                color = ZoraThemeColors.muted, fontSize = 8.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Gol ${player.goals}  ·  Assist ${player.assists}  ·  Tembakan ${player.shotsOnTarget}  ·  Key pass ${player.keyPasses}",
                color = ZoraThemeColors.muted, fontSize = 8.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rating?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "—",
                color = ratingColor, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Text("RATING", color = ZoraThemeColors.muted, fontSize = 7.sp,
                fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
        }
    }
}
