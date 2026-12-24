package com.zora.sports

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RuangMusicPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var query by remember { mutableStateOf("") }
    var lastSearch by remember { mutableStateOf("") }
    val accent = ZoraThemeColors.accent
    val text = ZoraThemeColors.text
    val muted = ZoraThemeColors.muted
    val panel = ZoraThemeColors.panel
    val border = ZoraThemeColors.border
    val suggestions = listOf("Lagu populer", "Soundtrack", "Pop Indonesia", "Rock", "Lo-fi", "Musik santai")

    fun searchMusic(value: String) {
        val clean = value.trim()
        if (clean.isNotEmpty()) {
            lastSearch = clean
            runCatching {
                uriHandler.openUri("https://music.youtube.com/search?q=" + Uri.encode(clean))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZoraThemeColors.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = text)
            }
            Column(Modifier.weight(1f)) {
                Text("ZORASPORTS • AUDIO", color = accent, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text("Ruang Music", color = text, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Icon(Icons.Default.Headphones, contentDescription = null, tint = accent,
                modifier = Modifier.size(25.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF163B53), Color(0xFF102638), ZoraThemeColors.background)
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("YOUR SOUND SPACE", color = Color(0xFF8EDCF0), fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Temukan musik\nyang kamu suka.", color = Color.White,
                    fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
                Text("Cari lagu dan playlist lewat YouTube Music, dengan ruang khusus di ZORASPORTS.",
                    color = Color(0xFFB9CBD8), fontSize = 12.sp, lineHeight = 18.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White)
                        .padding(start = 13.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF536777))
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.material3.TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Cari lagu, artis, album…", fontSize = 12.sp) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF142635),
                            unfocusedTextColor = Color(0xFF142635),
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = Color(0xFF087F9A)
                        )
                    )
                    IconButton(
                        onClick = { searchMusic(query) },
                        enabled = query.isNotBlank(),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(accent)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Cari",
                            tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("JELAJAHI", color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Pilih suasana musik untuk mulai mencari.", color = muted, fontSize = 11.sp)
                val rows = suggestions.chunked(2)
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(panel)
                                    .border(1.dp, border, RoundedCornerShape(15.dp))
                                    .clickable { searchMusic(item) }
                                    .padding(horizontal = 12.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null,
                                    tint = accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(item, color = text, fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LANJUTKAN DI YOUTUBE MUSIC", color = text, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(panel)
                        .border(1.dp, border, RoundedCornerShape(18.dp))
                        .clickable { searchMusic(query.ifBlank { "musik populer" }) }
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(46.dp).clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null,
                            tint = accent, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Buka pencarian musik", color = text, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                        Text("Lagu dan playlist dibuka melalui layanan resmi",
                            color = muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = accent,
                        modifier = Modifier.size(18.dp))
                }
                if (lastSearch.isNotBlank()) {
                    Text("Pencarian terakhir: $lastSearch", color = muted, fontSize = 10.sp)
                }
            }

            Text(
                "Info: pemutaran dan akun mengikuti aplikasi/layanan resmi YouTube Music. Ruang Music menyediakan antarmuka pencarian native ZORASPORTS; tidak mengambil atau mengekstrak audio.",
                color = muted, fontSize = 10.sp, lineHeight = 15.sp,
                modifier = Modifier.padding(bottom = 22.dp)
            )
        }
    }
}
