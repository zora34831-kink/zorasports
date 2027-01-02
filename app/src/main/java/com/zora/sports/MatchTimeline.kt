package com.zora.sports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
    val assist: String,
    val type: String,
    val detail: String
)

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
                    assist = assist?.get("name")?.takeUnless { it.isJsonNull }?.asString.orEmpty(),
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
fun MatchDetailsDialog(fixtureId: Int, homeName: String, awayName: String, onDismiss: () -> Unit) {
    var tab by remember(fixtureId) { mutableIntStateOf(0) }
    var events by remember(fixtureId) { mutableStateOf<List<MatchEvent>?>(null) }
    var stats by remember(fixtureId) { mutableStateOf<List<MatchStat>?>(null) }
    var error by remember(fixtureId) { mutableStateOf<String?>(null) }
    LaunchedEffect(fixtureId) {
        try {
            events = loadMatchEvents(fixtureId)
            stats = loadMatchStats(fixtureId)
        } catch (e: Exception) { error = e.message ?: "Detail pertandingan tidak tersedia." }
    }
    val goals = events.orEmpty().filter { it.type.equals("Goal", true) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(ZoraThemeColors.panel)
                .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("MATCH CENTER", color = ZoraThemeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("Detail pertandingan", color = ZoraThemeColors.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text("$homeName  •  $awayName", color = ZoraThemeColors.muted, fontSize = 10.sp)
                }
                TextButton(onClick = onDismiss) { Text("TUTUP", color = ZoraThemeColors.muted) }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ZoraThemeColors.panelLight).padding(3.dp)) {
                listOf("TIMELINE", "STATISTIK").forEachIndexed { index, label ->
                    Surface(
                        onClick = { tab = index },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(9.dp),
                        color = if (tab == index) ZoraThemeColors.panel else Color.Transparent
                    ) {
                        Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (tab == index) ZoraThemeColors.text else ZoraThemeColors.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            when {
                error != null -> Text(error.orEmpty(), color = ZoraThemeColors.muted, fontSize = 12.sp)
                (if (tab == 0) events == null else stats == null) -> Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ZoraThemeColors.accent) }
                tab == 0 -> {
                    Text("PENCETAK GOL", color = ZoraThemeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    if (goals.isEmpty()) Text("Belum ada gol tercatat.", color = ZoraThemeColors.muted, fontSize = 11.sp)
                    else goals.forEach { goal ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${goal.elapsed}'${goal.extra?.let { "+$it" } ?: ""}", color = ZoraThemeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(44.dp))
                            Column(Modifier.weight(1f)) {
                                Text(goal.player.ifBlank { "Pencetak gol" }, color = ZoraThemeColors.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(goal.team, color = ZoraThemeColors.muted, fontSize = 9.sp)
                                if (goal.detail.isNotBlank()) Text(goal.detail, color = ZoraThemeColors.muted, fontSize = 9.sp)
                            }
                        }
                        HorizontalDivider(color = ZoraThemeColors.border.copy(alpha = 0.55f))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text("SEMUA KEJADIAN", color = ZoraThemeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(events.orEmpty()) { event ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Text("${event.elapsed}'${event.extra?.let { "+$it" } ?: ""}", color = ZoraThemeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(listOf(event.type, event.detail).filter { it.isNotBlank() }.joinToString(" • "), color = ZoraThemeColors.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    if (event.player.isNotBlank()) Text(event.player, color = ZoraThemeColors.muted, fontSize = 9.sp)
                                    if (event.assist.isNotBlank()) Text("Assist: ${event.assist}", color = ZoraThemeColors.muted, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (stats.isNullOrEmpty()) Text("Statistik belum tersedia untuk pertandingan ini.", color = ZoraThemeColors.muted, fontSize = 11.sp)
                    else {
                        val types = stats.orEmpty().map { it.type }.distinct()
                        LazyColumn(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(types) { type ->
                                val values = stats.orEmpty().filter { it.type == type }
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(type, color = ZoraThemeColors.text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(values.getOrNull(0)?.value ?: "—", color = ZoraThemeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(values.getOrNull(1)?.value ?: "—", color = ZoraThemeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(ZoraThemeColors.panelLight))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(values.getOrNull(0)?.team ?: homeName, color = ZoraThemeColors.muted, fontSize = 8.sp)
                                        Text(values.getOrNull(1)?.team ?: awayName, color = ZoraThemeColors.muted, fontSize = 8.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
