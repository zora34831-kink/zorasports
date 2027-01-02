package com.zora.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException


private object LiveMatchCache {
    private const val CACHE_TTL_MS = 60_000L
    private data class Entry(val matches: List<FixtureItem>, val savedAt: Long)
    private var today: Entry? = null
    private var live: Entry? = null

    @Synchronized
    fun get(liveOnly: Boolean): List<FixtureItem>? {
        val entry = if (liveOnly) live else today
        return entry?.takeIf { System.currentTimeMillis() - it.savedAt < CACHE_TTL_MS }?.matches
    }

    @Synchronized
    fun put(liveOnly: Boolean, matches: List<FixtureItem>) {
        val entry = Entry(matches, System.currentTimeMillis())
        if (liveOnly) live = entry else today = entry
    }
}

@Composable
fun LiveMatchSection(
    showHeader: Boolean = true,
    matchLimit: Int? = 10,
    enableSearch: Boolean = false,
    selectedLeagueIds: Set<String> = emptySet(),
    favoriteClubNames: List<String> = emptyList(),
    feedMode: String = "all"
) {
    var searchQuery by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<FixtureItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var liveOnly by remember { mutableStateOf(false) }
    var refreshVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(liveOnly, refreshVersion) {
        val cachedMatches = LiveMatchCache.get(liveOnly)
        if (refreshVersion == 0 && cachedMatches != null) {
            matches = cachedMatches
            loading = false
            error = null
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            matches = withTimeout(20000L) {
                if (liveOnly) FootballRepository.getLiveMatches()
                else FootballRepository.getTodayMatches()
            }.also { LiveMatchCache.put(liveOnly, it) }
        } catch (e: TimeoutCancellationException) {
            error = "Koneksi terlalu lama. Periksa internet lalu coba lagi."
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            error = when (e.code()) {
                401, 403 -> "Akses data pertandingan ditolak. Periksa konfigurasi API."
                429 -> "Batas permintaan data tercapai. Coba beberapa saat lagi."
                in 500..599 -> "Server data pertandingan sedang bermasalah."
                else -> "Permintaan gagal (${e.code()}). Coba muat ulang."
            }
        } catch (e: IOException) {
            error = "Tidak dapat terhubung ke internet."
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() }
                ?: "Gagal memuat pertandingan. Coba lagi."
        } finally {
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("MATCH CENTER", color = ZoraThemeColors.accent, fontSize = 9.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("Pertandingan", color = ZoraThemeColors.text, fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold)
                }
                IconButton(onClick = { refreshVersion++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang",
                        tint = ZoraThemeColors.muted)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ZoraThemeColors.panel)
                .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(14.dp))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            MatchFilter("Hari ini", !liveOnly, Modifier.weight(1f)) { liveOnly = false }
            MatchFilter("Sedang berlangsung", liveOnly, Modifier.weight(1f)) { liveOnly = true }
            IconButton(onClick = { refreshVersion++ }, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Muat ulang pertandingan",
                    tint = ZoraThemeColors.muted, modifier = Modifier.size(18.dp))
            }
        }

        if (enableSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Cari tim atau kompetisi...", color = ZoraThemeColors.muted, fontSize = 12.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Cari pertandingan", tint = ZoraThemeColors.muted)
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ZoraThemeColors.text,
                    unfocusedTextColor = ZoraThemeColors.text,
                    focusedBorderColor = ZoraThemeColors.accent,
                    unfocusedBorderColor = ZoraThemeColors.border,
                    cursorColor = ZoraThemeColors.accent,
                    focusedContainerColor = ZoraThemeColors.panel,
                    unfocusedContainerColor = ZoraThemeColors.panel
                )
            )
        }

        val filteredMatches = remember(matches, selectedLeagueIds, searchQuery, favoriteClubNames, feedMode) {
            val query = searchQuery.trim()
            val favoriteNames = favoriteClubNames.map { it.trim() }.filter { it.isNotBlank() }
            val filtered = matches.filter { match ->
                val leagueMatches = selectedLeagueIds.isEmpty() ||
                    match.league?.id?.toString()?.let { it in selectedLeagueIds } == true
                val queryMatches = query.isEmpty() ||
                    match.teams?.home?.name?.contains(query, ignoreCase = true) == true ||
                    match.teams?.away?.name?.contains(query, ignoreCase = true) == true ||
                    match.league?.name?.contains(query, ignoreCase = true) == true
                leagueMatches && queryMatches
            }
            when (feedMode) {
                "random" -> filtered.shuffled()
                "favorite" -> filtered.sortedByDescending { match ->
                    favoriteNames.any { name ->
                        match.teams?.home?.name?.contains(name, ignoreCase = true) == true ||
                        match.teams?.away?.name?.contains(name, ignoreCase = true) == true
                    }
                }
                else -> filtered
            }
        }
        val visibleMatches = if (matchLimit == null) filteredMatches else filteredMatches.take(matchLimit)

        when {
            loading -> ZoraSkeletonLoading(rows = 3, cardHeight = 76.dp)
            error != null -> {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(ZoraThemeColors.panel.copy(alpha = 0.88f))
                        .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(20.dp))
                        .padding(17.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("DATA BELUM TERSEDIA", color = ZoraThemeColors.text,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                    Text(error.orEmpty(), color = ZoraThemeColors.muted,
                        fontSize = 11.sp, lineHeight = 16.sp)
                    TextButton(onClick = { refreshVersion++ }) {
                        Text("COBA LAGI", color = ZoraThemeColors.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            filteredMatches.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(ZoraThemeColors.panel.copy(alpha = 0.82f))
                        .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Default.SportsSoccer, contentDescription = null,
                        tint = ZoraThemeColors.muted, modifier = Modifier.size(25.dp))
                    Text(
                        if (searchQuery.isNotBlank()) "Pertandingan tidak ditemukan"
                        else if (liveOnly) "Belum ada pertandingan live"
                        else "Belum ada jadwal hari ini",
                        color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text("Coba periksa kembali nanti.", color = ZoraThemeColors.muted, fontSize = 10.sp)
                }
            }
            else -> {
                visibleMatches.forEach { match ->
                    key(match.fixture?.id ?: match.hashCode()) {
                        ApiMatchCard(match)
                    }
                }
                if (filteredMatches.size > visibleMatches.size) {
                    Text(
                        "Menampilkan " + visibleMatches.size + " dari " + filteredMatches.size + " pertandingan.",
                        color = ZoraThemeColors.muted,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchFilter(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ZoraThemeColors.panel else Color.Transparent,
        border = if (selected) androidx.compose.foundation.BorderStroke(
            1.dp, ZoraThemeColors.border.copy(alpha = 0.85f)
        ) else null
    ) {
        Box(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) ZoraThemeColors.text else ZoraThemeColors.muted,
                fontSize = 9.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1)
        }
    }
}

@Composable
fun ApiMatchCard(match: FixtureItem) {
    val fixture = match.fixture ?: return
    val league = match.league ?: return
    val teams = match.teams ?: return
    val homeTeam = teams.home
    val awayTeam = teams.away
    val goals = match.goals
    val status = fixture.status?.short ?: "NS"
    val elapsed = fixture.status?.elapsed
    var showLineups by remember(fixture.id) { mutableStateOf(false) }
    var showTimeline by remember(fixture.id) { mutableStateOf(false) }
    val isLive = status in listOf("1H", "HT", "2H", "ET", "BT", "P", "LIVE")
    val statusLabel = when (status) {
        "NS" -> "Belum dimulai"
        "FT" -> "FT"
        "AET" -> "AET"
        "PEN" -> "PEN"
        "HT" -> "HT"
        "1H" -> "Babak pertama"
        "2H" -> "Babak kedua"
        "ET" -> "ET"
        "BT" -> "Jeda perpanjangan"
        "P" -> "Adu penalti"
        "PST" -> "Ditunda"
        "CANC" -> "Dibatalkan"
        "SUSP", "ABD" -> "Dihentikan"
        "INT" -> "Terhenti sementara"
        "TBD" -> "Waktu belum ditentukan"
        else -> status
    }
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .background(ZoraThemeColors.panel)
            .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(15.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = league.logo, contentDescription = null,
                modifier = Modifier.size(16.dp), contentScale = ContentScale.Fit)
            Spacer(Modifier.width(7.dp))
            Text(league.name ?: "Kompetisi", color = ZoraThemeColors.muted,
                fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, modifier = Modifier.weight(1f))
            Surface(color = if (isLive) Color(0xFF5B252D) else ZoraThemeColors.panelLight,
                shape = RoundedCornerShape(6.dp)) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (isLive) Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFFF737D)))
                    Text(if (isLive) "LIVE" else statusLabel.uppercase(),
                        color = if (isLive) Color(0xFFFFA0A6) else ZoraThemeColors.muted,
                        fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp)
                }
            }
        }
        Spacer(Modifier.height(15.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                TeamBadge(homeTeam?.logo, homeTeam?.name ?: "Kandang")
                Text(homeTeam?.name ?: "Kandang", color = ZoraThemeColors.text,
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, lineHeight = 13.sp, textAlign = TextAlign.Center)
            }
            Column(Modifier.width(100.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ScoreFlip("${goals?.home ?: "–"} : ${goals?.away ?: "–"}")
                Text(when {
                    isLive && elapsed != null -> "$elapsed′"
                    isLive -> "BERLANGSUNG"
                    else -> statusLabel.uppercase()
                }, color = if (isLive) Color(0xFFFF858D) else ZoraThemeColors.muted,
                    fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp)
                if (status == "NS") KickoffCountdown(fixture.date)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                TeamBadge(awayTeam?.logo, awayTeam?.name ?: "Tandang")
                Text(awayTeam?.name ?: "Tandang", color = ZoraThemeColors.text,
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, lineHeight = 13.sp, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ZoraThemeColors.border)
        Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("DETAIL PERTANDINGAN", color = ZoraThemeColors.muted, fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { showTimeline = true }, enabled = fixture.id != null,
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 3.dp)) {
                Text("DETAIL", color = ZoraThemeColors.accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { showLineups = true }, enabled = fixture.id != null,
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 3.dp)) {
                Text("SUSUNAN PEMAIN", color = ZoraThemeColors.accent,
                    fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.ChevronRight, null, tint = ZoraThemeColors.accent,
                    modifier = Modifier.size(13.dp))
            }
        }
    }
    if (showLineups && fixture.id != null) {
        LineupDialog(fixtureId = fixture.id, onDismiss = { showLineups = false })
    }
    if (showTimeline && fixture.id != null) {
        MatchDetailsDialog(
            fixtureId = fixture.id,
            homeName = homeTeam?.name ?: "Kandang",
            awayName = awayTeam?.name ?: "Tandang",
            homeLogo = homeTeam?.logo,
            awayLogo = awayTeam?.logo,
            homeScore = goals?.home?.toString() ?: "–",
            awayScore = goals?.away?.toString() ?: "–",
            status = status,
            elapsed = elapsed,
            onDismiss = { showTimeline = false }
        )
    }
}

@Composable
private fun TeamBadge(logo: String?, teamName: String) {
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
            .background(ZoraThemeColors.panelLight)
            .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (!logo.isNullOrBlank()) {
            AsyncImage(model = logo, contentDescription = "$teamName logo",
                modifier = Modifier.size(29.dp), contentScale = ContentScale.Fit)
        } else {
            Icon(Icons.Default.SportsSoccer, contentDescription = null,
                tint = ZoraThemeColors.muted, modifier = Modifier.size(20.dp))
        }
    }
}
