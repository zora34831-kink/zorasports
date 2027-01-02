package com.zora.sports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.OffsetDateTime
import java.time.Duration
import java.util.concurrent.TimeUnit

private data class MatchEvent(
    val elapsed: Int,
    val extra: Int?,
    val team: String,
    val player: String,
    val playerId: Int?,
    val assist: String,
    val assistId: Int?,
    val type: String,
    val detail: String
)


private val playerPhotoCache = mutableMapOf<Int, String>()

private suspend fun loadPlayerPhotos(playerIds: Set<Int>): Map<Int, String> = withContext(Dispatchers.IO) {
    val result = mutableMapOf<Int, String>()
    val client = OkHttpClient.Builder().callTimeout(8, TimeUnit.SECONDS).build()
    playerIds.filter { it > 0 }.distinct().take(10).forEach { playerId ->
        playerPhotoCache[playerId]?.let { result[playerId] = it } ?: runCatching {
            val request = Request.Builder()
                .url("https://v3.football.api-sports.io/players/profiles?player=$playerId")
                .header("x-apisports-key", BuildConfig.FOOTBALL_API_KEY)
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
                    root.getAsJsonArray("response")?.firstOrNull()?.asJsonObject
                        ?.getAsJsonObject("player")?.get("photo")
                        ?.takeUnless { it.isJsonNull }?.asString
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
            playerPhotoCache[playerId] = it
            result[playerId] = it
        }
    }
    result
}

@Composable
private fun FloodlightOverlay() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, androidx.compose.animation.core.tween(1450)) }
    if (progress.value < 1f) {
        Canvas(Modifier.fillMaxSize()) {
            val remaining = 1f - progress.value
            drawRect(Color.Black.copy(alpha = 0.82f * remaining))
            val beam = Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0xFFBFE8FF).copy(alpha = 0.42f * remaining), Color.Transparent)
            )
            val leftX = size.width * (0.10f + 0.40f * progress.value)
            val rightX = size.width * (0.90f - 0.40f * progress.value)
            drawLine(beam, Offset(leftX, 0f), Offset(leftX, size.height), strokeWidth = size.width * 0.34f)
            drawLine(beam, Offset(rightX, 0f), Offset(rightX, size.height), strokeWidth = size.width * 0.34f)
        }
    }
}

@Composable
private fun SubstitutionPlayer(name: String, photo: String?, outgoing: Boolean) {
    val accent = if (outgoing) Color(0xFFFF777F) else Color(0xFF55D6A0)
    Column(Modifier.width(94.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp))
            .background(ZoraThemeColors.panelLight)
            .border(1.5.dp, accent, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            if (!photo.isNullOrBlank()) {
                coil.compose.AsyncImage(model = photo, contentDescription = name,
                    modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            } else {
                Text(name.take(1).uppercase().ifBlank { "?" }, color = accent,
                    fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Text(name.ifBlank { "Pemain" }, color = ZoraThemeColors.text, fontSize = 10.sp,
            fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(if (outgoing) "KELUAR" else "MASUK", color = accent, fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
    }
}

@Composable
private fun SubstitutionEventCard(event: MatchEvent, outgoingPhoto: String?, incomingPhoto: String?) {
    AnimatedVisibility(visible = true, enter = fadeIn(androidx.compose.animation.core.tween(420)) +
        slideInHorizontally(androidx.compose.animation.core.tween(420)) { it / 10 }) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(ZoraThemeColors.panel)
            .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${event.elapsed}′${event.extra?.let { "+$it" } ?: ""}",
                    color = ZoraThemeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(9.dp))
                Text(event.team, color = ZoraThemeColors.muted, fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                Text("PERGANTIAN", color = ZoraThemeColors.text, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly) {
                SubstitutionPlayer(event.player, outgoingPhoto, outgoing = true)
                Text("→", color = ZoraThemeColors.muted, fontSize = 25.sp, fontWeight = FontWeight.Light)
                SubstitutionPlayer(event.assist, incomingPhoto, outgoing = false)
            }
        }
        FloodlightOverlay()
        }
    }
}

private suspend fun loadMatchEvents(fixtureId: Int): List<MatchEvent> = withContext(Dispatchers.IO) {
    require(BuildConfig.FOOTBALL_API_KEY.isNotBlank()) { "Data pertandingan belum dikonfigurasi." }
    val request = Request.Builder()
        .url("https://v3.football.api-sports.io/fixtures/events?fixture=$fixtureId")
        .header("x-apisports-key", BuildConfig.FOOTBALL_API_KEY)
        .build()
    val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IllegalStateException("Timeline gagal dimuat (HTTP ${response.code}).")
        val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
        val errors = root.get("errors")
        if (errors != null && errors.toString() !in listOf("[]", "{}", "\"\"")) {
            throw IllegalStateException("Data timeline tidak tersedia.")
        }
        root.getAsJsonArray("response")?.mapNotNull { element ->
            runCatching {
                val item = element.asJsonObject
                val time = item.getAsJsonObject("time")
                val team = item.getAsJsonObject("team")
                val player = item.getAsJsonObject("player")
                val assist = item.getAsJsonObject("assist")
                MatchEvent(
                    elapsed = time?.get("elapsed")?.takeUnless { it.isJsonNull }?.asInt ?: 0,
                    extra = time?.get("extra")?.takeUnless { it.isJsonNull }?.asInt,
                    team = team?.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    player = player?.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    playerId = player?.get("id")?.takeUnless { it.isJsonNull }?.asInt,
                    assist = assist?.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
                    assistId = assist?.get("id")?.takeUnless { it.isJsonNull }?.asInt,
                    type = item.get("type")?.asString.orEmpty(),
                    detail = item.get("detail")?.asString.orEmpty()
                )
            }.getOrNull()
        }.orEmpty().sortedBy { it.elapsed }
    }
}

@Composable
fun ScoreFlip(value: String) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(260)))
                .togetherWith(slideOutVertically(tween(210)) { -it / 2 } + fadeOut(tween(210)))
                .using(SizeTransform(clip = false))
        },
        label = "score_flip"
    ) { score ->
        Text(score, color = ZoraThemeColors.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun KickoffCountdown(date: String?) {
    val target = remember(date) { runCatching { OffsetDateTime.parse(date).toInstant().toEpochMilli() }.getOrNull() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(target) {
        while (target != null && target > now) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    if (target != null && target > now) {
        val seconds = ((target - now) / 1000).coerceAtLeast(0)
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        Text(
            if (days > 0) "KICK-OFF ${days}H ${hours.toString().padStart(2,'0')}:${minutes.toString().padStart(2,'0')}"
            else "KICK-OFF ${hours.toString().padStart(2,'0')}:${minutes.toString().padStart(2,'0')}:${secs.toString().padStart(2,'0')}",
            color = ZoraThemeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MatchTimelineDialog(fixtureId: Int, homeName: String, awayName: String, onDismiss: () -> Unit) {
    var events by remember(fixtureId) { mutableStateOf<List<MatchEvent>?>(null) }
    var error by remember(fixtureId) { mutableStateOf<String?>(null) }
    LaunchedEffect(fixtureId) {
        try { events = loadMatchEvents(fixtureId) }
        catch (e: Exception) { error = e.message ?: "Timeline tidak tersedia." }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(ZoraThemeColors.panel)
                .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("MATCH TIMELINE", color = ZoraThemeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("Alur pertandingan", color = ZoraThemeColors.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                TextButton(onClick = onDismiss) { Text("TUTUP", color = ZoraThemeColors.muted) }
            }
            Text("$homeName  •  $awayName", color = ZoraThemeColors.muted, fontSize = 10.sp)
            when {
                events == null && error == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ZoraThemeColors.accent) }
                error != null -> Text(error.orEmpty(), color = ZoraThemeColors.muted, fontSize = 12.sp)
                events.isNullOrEmpty() -> Text("Belum ada kejadian pertandingan.", color = ZoraThemeColors.muted, fontSize = 12.sp)
                else -> Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    events.orEmpty().forEach { event ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
                            Text("${event.elapsed}'${event.extra?.let { "+$it" } ?: ""}", color = ZoraThemeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(42.dp))
                            Box(Modifier.padding(top = 3.dp).size(7.dp).clip(CircleShape).background(if (event.type.equals("Goal", true)) Color(0xFF50D69A) else ZoraThemeColors.accent))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(listOf(event.type, event.detail).filter { it.isNotBlank() }.joinToString(" • "), color = ZoraThemeColors.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                if (event.player.isNotBlank()) Text(event.player, color = ZoraThemeColors.text, fontSize = 10.sp)
                                if (event.assist.isNotBlank()) Text("Assist: ${event.assist}", color = ZoraThemeColors.muted, fontSize = 9.sp)
                                if (event.team.isNotBlank()) Text(event.team, color = ZoraThemeColors.muted, fontSize = 9.sp)
                            }
                        }
                        HorizontalDivider(color = ZoraThemeColors.border.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}


private data class MatchStat(val team: String, val type: String, val value: String)
private data class GoalScorer(val minute: Int, val extra: Int?, val player: String, val team: String, val detail: String)

private suspend fun loadMatchStats(fixtureId: Int): List<MatchStat> = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url("https://v3.football.api-sports.io/fixtures/statistics?fixture=$fixtureId")
        .header("x-apisports-key", BuildConfig.FOOTBALL_API_KEY).build()
    val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IllegalStateException("Statistik gagal dimuat (HTTP ${response.code}).")
        val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
        root.getAsJsonArray("response")?.flatMap { teamElement ->
            val teamObject = teamElement.asJsonObject
            val teamName = teamObject.getAsJsonObject("team")?.get("name")?.asString.orEmpty()
            teamObject.getAsJsonArray("statistics")?.mapNotNull { statElement ->
                val stat = statElement.asJsonObject
                val type = stat.get("type")?.asString ?: return@mapNotNull null
                val value = stat.get("value")?.takeUnless { it.isJsonNull }?.asString
                    ?: stat.get("value")?.takeUnless { it.isJsonNull }?.toString()
                    ?: "—"
                MatchStat(teamName, type, value)
            }.orEmpty()
        }.orEmpty()
    }
}

@Composable
private fun MatchTeamHeader(name: String, logo: String?) {
    Column(Modifier.width(104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(ZoraThemeColors.panelLight)
            .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            if (!logo.isNullOrBlank()) coil.compose.AsyncImage(model = logo, contentDescription = "$name logo", modifier = Modifier.size(48.dp))
            else Text(name.take(2).uppercase(), color = ZoraThemeColors.accent, fontWeight = FontWeight.ExtraBold)
        }
        Text(name, color = ZoraThemeColors.text, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2,
            lineHeight = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun StatComparison(type: String, home: String, away: String) {
    fun number(value: String): Double? = Regex("""-?\d+(?:[.,]\d+)?""").find(value.replace(",", "."))?.value?.toDoubleOrNull()
    val h = number(home); val a = number(away)
    val total = if (h != null && a != null && h + a > 0) h + a else 0.0
    val ratio = if (total > 0 && h != null) (h / total).toFloat().coerceIn(0f, 1f) else 0.5f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(home, color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(type.uppercase(), color = ZoraThemeColors.muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Text(away, color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        Row(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(ZoraThemeColors.panelLight)) {
            Box(Modifier.weight(if (total > 0) ratio.coerceAtLeast(0.015f) else 1f).fillMaxHeight().background(ZoraThemeColors.accent))
            Box(Modifier.weight(if (total > 0) (1f - ratio).coerceAtLeast(0.015f) else 1f).fillMaxHeight().background(Color(0xFF65758F)))
        }
    }
}

@Composable
fun MatchDetailsDialog(
    fixtureId: Int, homeName: String, awayName: String, homeLogo: String?, awayLogo: String?,
    homeScore: String, awayScore: String, status: String, elapsed: Int?, onDismiss: () -> Unit
) {
    var events by remember(fixtureId) { mutableStateOf<List<MatchEvent>?>(null) }
    var stats by remember(fixtureId) { mutableStateOf<List<MatchStat>?>(null) }
    var eventError by remember(fixtureId) { mutableStateOf(false) }
    var statError by remember(fixtureId) { mutableStateOf(false) }
    var playerPhotos by remember(fixtureId) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    LaunchedEffect(fixtureId) {
        try {
            val loadedEvents = loadMatchEvents(fixtureId)
            events = loadedEvents
            val substitutions = loadedEvents.filter {
                it.type.contains("subst", ignoreCase = true) ||
                    it.detail.contains("substitution", ignoreCase = true)
            }
            val ids = substitutions.flatMap { listOfNotNull(it.playerId, it.assistId) }.toSet()
            if (ids.isNotEmpty()) playerPhotos = loadPlayerPhotos(ids)
        } catch (_: Exception) { eventError = true }
        try { stats = loadMatchStats(fixtureId) } catch (_: Exception) { statError = true }
    }
    val goals = events.orEmpty().filter { it.type.equals("Goal", true) }
    val substitutions = events.orEmpty().filter {
        it.type.contains("subst", ignoreCase = true) ||
            it.detail.contains("substitution", ignoreCase = true)
    }
    val live = status in listOf("1H", "HT", "2H", "ET", "BT", "P", "LIVE")
    val statusText = when { live && elapsed != null -> "$elapsed′ LIVE"; live -> "LIVE"; status == "NS" -> "BELUM DIMULAI"; else -> status }

    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(ZoraThemeColors.background)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("DETAIL PERTANDINGAN", color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("TUTUP", color = ZoraThemeColors.accent) }
            }
            HorizontalDivider(color = ZoraThemeColors.border)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(ZoraThemeColors.panel)
                        .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(26.dp)).padding(vertical = 23.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Surface(color = if (live) Color(0xFF48252D) else ZoraThemeColors.panelLight, shape = CircleShape) {
                            Text(statusText, color = if (live) Color(0xFFFF9AA2) else ZoraThemeColors.muted, fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                            MatchTeamHeader(homeName, homeLogo)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(homeScore + " : " + awayScore, color = ZoraThemeColors.text, fontSize = 25.sp, fontWeight = FontWeight.Black)
                                Text("SKOR", color = ZoraThemeColors.muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            MatchTeamHeader(awayName, awayLogo)
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("PENCETAK GOL", color = ZoraThemeColors.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        when {
                            events == null && !eventError -> Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ZoraThemeColors.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                            goals.isEmpty() -> Text(if (eventError) "Data pencetak gol belum tersedia." else "Belum ada gol tercatat.", color = ZoraThemeColors.muted, fontSize = 11.sp)
                            else -> goals.forEach { goal ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ZoraThemeColors.panel)
                                    .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(14.dp)).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(goal.elapsed.toString() + "′" + (goal.extra?.let { "+$it" } ?: ""), color = ZoraThemeColors.accent,
                                        fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(48.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(goal.player.ifBlank { "Pencetak gol" }, color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(goal.team, color = ZoraThemeColors.muted, fontSize = 9.sp)
                                    }
                                    Text("GOAL", color = Color(0xFF68D7A6), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("PERGANTIAN PEMAIN", color = ZoraThemeColors.text, fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold)
                        when {
                            events == null && !eventError -> Box(Modifier.fillMaxWidth().height(36.dp),
                                contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ZoraThemeColors.accent,
                                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                            substitutions.isEmpty() -> Text(
                                if (eventError) "Data pergantian pemain belum tersedia."
                                else "Belum ada pergantian pemain.",
                                color = ZoraThemeColors.muted, fontSize = 11.sp)
                            else -> substitutions.forEach { substitution ->
                                SubstitutionEventCard(
                                    event = substitution,
                                    outgoingPhoto = substitution.playerId?.let { playerPhotos[it] },
                                    incomingPhoto = substitution.assistId?.let { playerPhotos[it] }
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("STATISTIK PERTANDINGAN", color = ZoraThemeColors.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(homeName, color = ZoraThemeColors.muted, fontSize = 9.sp, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("PERBANDINGAN", color = ZoraThemeColors.muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                            Text(awayName, color = ZoraThemeColors.muted, fontSize = 9.sp, modifier = Modifier.weight(1f),
                                maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        when {
                            stats == null && !statError -> Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ZoraThemeColors.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                            stats.isNullOrEmpty() -> Text(if (statError) "Statistik belum dapat dimuat." else "Statistik belum tersedia untuk pertandingan ini.",
                                color = ZoraThemeColors.muted, fontSize = 11.sp)
                            else -> stats.orEmpty().map { it.type }.distinct().forEach { type ->
                                val values = stats.orEmpty().filter { it.type == type }
                                StatComparison(type, values.getOrNull(0)?.value ?: "—", values.getOrNull(1)?.value ?: "—")
                            }
                        }
                    }
                }
            }
        }
        FloodlightOverlay()
        }
    }
}
