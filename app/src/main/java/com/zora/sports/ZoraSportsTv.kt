package com.zora.sports

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.scale

private data class TvDestination(val label: String, val icon: ImageVector)

@Composable
fun ZoraSportsTvApp() {
    NotificationScheduleSync()
    AppUpdateNotice()
    val destinations = listOf(
        TvDestination("BERANDA", Icons.Default.Home),
        TvDestination("LIVE SCORE", Icons.Default.SportsSoccer),
        TvDestination("SIARAN", Icons.Default.PlayCircle),
        TvDestination("JADWAL", Icons.Default.CalendarMonth),
        TvDestination("LIGA", Icons.Default.EmojiEvents),
        TvDestination("FAVORIT", Icons.Default.Star),
        TvDestination("BERITA", Icons.Default.Newspaper),
        TvDestination("NOTIFIKASI", Icons.Default.Notifications)
    )
    val context = LocalContext.current
    val themePrefs = remember {
        context.getSharedPreferences("zora_theme_settings", android.content.Context.MODE_PRIVATE)
    }
    var lightMode by remember { mutableStateOf(themePrefs.getBoolean("light_mode", false)) }
    SideEffect { ZoraThemeColors.isLight = lightMode }
    var selected by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    val firstNavFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstNavFocus.requestFocus() } }
    LaunchedEffect(settings) {
        if (!settings) runCatching { firstNavFocus.requestFocus() }
    }
    BackHandler(enabled = settings || selected != 0) {
        if (settings) settings = false else selected = 0
    }
    MaterialTheme(
        colorScheme = if (ZoraThemeColors.isLight) {
            lightColorScheme(
                primary = ZoraThemeColors.accent,
                background = ZoraThemeColors.background,
                surface = ZoraThemeColors.panel,
                surfaceVariant = ZoraThemeColors.panelLight,
                onBackground = ZoraThemeColors.text,
                onSurface = ZoraThemeColors.text,
                onSurfaceVariant = ZoraThemeColors.muted,
                outline = ZoraThemeColors.border,
                surfaceTint = ZoraThemeColors.accent
            )
        } else {
            darkColorScheme(
                primary = ZoraThemeColors.accent,
                background = ZoraThemeColors.background,
                surface = ZoraThemeColors.panel,
                surfaceVariant = ZoraThemeColors.panelLight,
                onBackground = ZoraThemeColors.text,
                onSurface = ZoraThemeColors.text,
                onSurfaceVariant = ZoraThemeColors.muted,
                outline = ZoraThemeColors.border,
                surfaceTint = ZoraThemeColors.accent
            )
        }
    ) {
        Row(
            Modifier.fillMaxSize().background(ZoraThemeColors.background)
        ) {
            Column(
                Modifier.width(236.dp).fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ZoraThemeColors.panelLight.copy(alpha = 0.82f),
                                ZoraThemeColors.navigation.copy(alpha = 0.96f),
                                ZoraThemeColors.background.copy(alpha = 0.98f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = ZoraThemeColors.border.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
                    )
                    .padding(horizontal = 17.dp, vertical = 25.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("ZORA", color = ZoraThemeColors.accent, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                Text("SPORTS", color = ZoraThemeColors.text, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("SPORTS CENTER", color = ZoraThemeColors.muted, fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(22.dp))
                destinations.forEachIndexed { index, item ->
                    val active = selected == index
                    val interaction = remember { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (focused) 1.045f else if (active) 1.015f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                        label = "tvNavScale"
                    )
                    val glassTop by animateColorAsState(
                        targetValue = when {
                            focused -> ZoraThemeColors.accent.copy(alpha = 0.34f)
                            active -> ZoraThemeColors.accent.copy(alpha = 0.20f)
                            else -> ZoraThemeColors.panelLight.copy(alpha = 0.06f)
                        },
                        animationSpec = spring(stiffness = 360f),
                        label = "tvNavGlassTop"
                    )
                    val glassBottom by animateColorAsState(
                        targetValue = when {
                            focused -> ZoraThemeColors.panelLight.copy(alpha = 0.72f)
                            active -> ZoraThemeColors.panelLight.copy(alpha = 0.42f)
                            else -> ZoraThemeColors.panel.copy(alpha = 0.12f)
                        },
                        animationSpec = spring(stiffness = 360f),
                        label = "tvNavGlassBottom"
                    )
                    Button(
                        onClick = { selected = index },
                        interactionSource = interaction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .then(if (index == 0) Modifier.focusRequester(firstNavFocus) else Modifier)
                            .scale(scale)
                            .clip(RoundedCornerShape(17.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(glassTop, glassBottom)
                                )
                            )
                            .border(
                                width = if (focused) 1.8.dp else if (active) 1.dp else 0.6.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        if (focused || active) ZoraThemeColors.accent.copy(alpha = 0.92f)
                                        else ZoraThemeColors.border.copy(alpha = 0.32f),
                                        ZoraThemeColors.panelLight.copy(alpha = if (focused) 0.72f else 0.18f),
                                        ZoraThemeColors.border.copy(alpha = 0.30f)
                                    )
                                ),
                                shape = RoundedCornerShape(17.dp)
                            ),
                        shape = RoundedCornerShape(17.dp),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            focusedElevation = 0.dp,
                            pressedElevation = 0.dp
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = if (active || focused) ZoraThemeColors.accent else ZoraThemeColors.muted
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        Icon(item.icon, null, Modifier.size(19.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(item.label, modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { settings = !settings },
                    modifier = Modifier.focusRequester(settingsFocus)
                ) {
                    Icon(Icons.Default.Settings, null, tint = ZoraThemeColors.muted)
                    Spacer(Modifier.width(8.dp))
                    Text("PENGATURAN", color = ZoraThemeColors.muted)
                }
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 23.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("ZORASPORTS / ANDROID TV", color = ZoraThemeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(destinations[selected].label, color = ZoraThemeColors.text, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                    Text("REMOTE READY", color = ZoraThemeColors.muted, fontSize = 9.sp, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
                        .background(ZoraThemeColors.panel)
                        .border(1.dp, ZoraThemeColors.border, RoundedCornerShape(22.dp))
                        .padding(15.dp)
                ) {
                    when {
                        settings -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("PENGATURAN", color = ZoraThemeColors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Button(onClick = {
                                lightMode = !lightMode
                                themePrefs.edit().putBoolean("light_mode", lightMode).apply()
                            }) {
                                Text(if (lightMode) "AKTIFKAN MODE GELAP" else "AKTIFKAN MODE TERANG")
                            }
                            Text("Gunakan tombol arah, OK, dan Back pada remote TV.", color = ZoraThemeColors.muted)
                        }
                        selected == 0 -> HomeScreen(
                            modifier = Modifier.fillMaxSize(),
                            onNavigate = { selected = it },
                            onFullscreen = {},
                            fullscreen = false,
                            onMenuClick = { settings = true },
                            onNotificationsClick = { selected = 7 }
                        )
                        selected == 1 -> MatchPage("SKOR LANGSUNG", "Pantau pertandingan yang sedang berlangsung.", Modifier.fillMaxSize())
                        selected == 2 -> UpdateAwareStreamScreen(Modifier.fillMaxSize())
                        selected == 3 -> MatchPage("JADWAL PERTANDINGAN", "Lihat pertandingan hari ini dan jadwal mendatang.", Modifier.fillMaxSize())
                        selected == 4 -> LeaguePage(Modifier.fillMaxSize())
                        selected == 5 -> FavoritePage(Modifier.fillMaxSize())
                        selected == 6 -> FootballNewsPage(Modifier.fillMaxSize())
                        else -> NotificationsScreen(Modifier.fillMaxSize(), onBack = { selected = 0 })
                    }
                }
            }
        }
    }
}
