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
