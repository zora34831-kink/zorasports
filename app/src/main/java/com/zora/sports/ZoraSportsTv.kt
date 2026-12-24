package com.zora.sports

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign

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
    var showTvWelcome by remember { mutableStateOf(true) }
    var introStage by remember { mutableIntStateOf(0) }
    val welcomeAlpha by animateFloatAsState(
        targetValue = if (showTvWelcome) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "tvWelcomeFade"
    )
    val welcomeScale by animateFloatAsState(
        targetValue = if (showTvWelcome) 1f else 1.025f,
        animationSpec = tween(durationMillis = 900),
        label = "tvWelcomeScale"
    )
    val welcomeLift by animateFloatAsState(
        targetValue = if (showTvWelcome) 0f else -12f,
        animationSpec = tween(durationMillis = 800),
        label = "tvWelcomeLift"
    )
    val introGlow = rememberInfiniteTransition(label = "tvIntroGlow")
    val glowAlpha by introGlow.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(1700), repeatMode = RepeatMode.Reverse),
        label = "tvIntroGlowAlpha"
    )
    val lightSweep by introGlow.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2300), repeatMode = RepeatMode.Restart),
        label = "tvIntroSweep"
    )
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(180)
        introStage = 1
        kotlinx.coroutines.delay(420)
        introStage = 2
        kotlinx.coroutines.delay(520)
        introStage = 3
        kotlinx.coroutines.delay(1550)
        showTvWelcome = false
    }
    val firstNavFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstNavFocus.requestFocus() } }
    LaunchedEffect(settings) {
        if (settings) {
            runCatching { settingsFocus.requestFocus() }
        } else {
            runCatching { firstNavFocus.requestFocus() }
        }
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
        Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxSize().background(ZoraThemeColors.background)
        ) {
            Column(
                Modifier.width(218.dp).fillMaxHeight()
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
                    .padding(horizontal = 15.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("ZORA", color = ZoraThemeColors.accent, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                Text("SPORTS", color = ZoraThemeColors.text, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("SPORTS CENTER", color = ZoraThemeColors.muted, fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(22.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(destinations.size) { index ->
                    val item = destinations[index]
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
            Column(Modifier.fillMaxSize().padding(start = 34.dp, end = 38.dp, top = 25.dp, bottom = 22.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("ZORASPORTS / ANDROID TV", color = ZoraThemeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text(destinations[selected].label, color = ZoraThemeColors.text, fontSize = 29.sp, fontWeight = FontWeight.Black)
                    }
                    Text("REMOTE READY", color = ZoraThemeColors.muted, fontSize = 9.sp, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxSize()) {
                    when {
                        settings -> Column(
                            Modifier.fillMaxSize().padding(28.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Text("PENGATURAN", color = ZoraThemeColors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Button(onClick = {
                                lightMode = !lightMode
                                themePrefs.edit().putBoolean("light_mode", lightMode).apply()
                            }) {
                                Text(if (lightMode) "AKTIFKAN MODE GELAP" else "AKTIFKAN MODE TERANG")
                            }
                            Text("Gunakan tombol arah, OK, dan Back pada remote TV.", color = ZoraThemeColors.muted)
                        }
                        selected == 0 -> TvHomeDashboard(
                            onNavigate = { selected = it },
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
        if (welcomeAlpha > 0.01f) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = welcomeAlpha
                        scaleX = welcomeScale
                        scaleY = welcomeScale
                        translationY = welcomeLift
                    }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF071426),
                                Color(0xFF0A1D36),
                                Color(0xFF06101F)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.fillMaxWidth(0.34f)
                        .height(2.dp)
                        .align(Alignment.Center)
                        .offset(x = (lightSweep * 760f - 380f).dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    ZoraThemeColors.accent.copy(alpha = 0.10f),
                                    ZoraThemeColors.accent.copy(alpha = glowAlpha),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier.fillMaxWidth(0.86f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Box(
                        Modifier.size(78.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        ZoraThemeColors.accent.copy(alpha = 0.24f),
                                        ZoraThemeColors.panelLight.copy(alpha = 0.72f),
                                        ZoraThemeColors.panel.copy(alpha = 0.40f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                ZoraThemeColors.accent.copy(alpha = glowAlpha),
                                RoundedCornerShape(25.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Z",
                            color = ZoraThemeColors.text,
                            fontSize = 49.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-3).sp
                        )
                    }
                    Spacer(Modifier.height(23.dp))
                    Text(
                        "ZORA SPORTS",
                        color = ZoraThemeColors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 6.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (introStage >= 1) 1f else 0f
                            translationY = if (introStage >= 1) 0f else 13f
                        }
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "MODE ANDROID TV",
                        color = ZoraThemeColors.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (introStage >= 1) 1f else 0f
                            translationY = if (introStage >= 1) 0f else 16f
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "WELCOME TO ZORASPORTS",
                        color = ZoraThemeColors.text,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (introStage >= 2) 1f else 0f
                            translationY = if (introStage >= 2) 0f else 22f
                            scaleX = if (introStage >= 2) 1f else 0.97f
                            scaleY = if (introStage >= 2) 1f else 0.97f
                        }
                    )
                    Spacer(Modifier.height(15.dp))
                    Text(
                        "CREATED BY ZORADEV",
                        color = ZoraThemeColors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 4.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (introStage >= 3) 1f else 0f
                            translationY = if (introStage >= 3) 0f else 12f
                        }
                    )
                    Spacer(Modifier.height(22.dp))
                    Box(
                        Modifier.width(190.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ZoraThemeColors.border.copy(alpha = 0.55f))
                    ) {
                        Box(
                            Modifier.fillMaxWidth(glowAlpha.coerceIn(0.25f, 0.85f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(ZoraThemeColors.accent)
                        )
                    }
                }
            }
        }
        }
    }
}


@Composable
private fun TvHomeDashboard(
    onNavigate: (Int) -> Unit,
    onNotificationsClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier.weight(1.15f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF123B68), Color(0xFF0A203A), Color(0xFF071426))))
                        .border(1.dp, ZoraThemeColors.accent.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 30.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("FOOTBALL • LIVE • NEWS", color = ZoraThemeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("SEMUA TENTANG\\nSEPAK BOLA.", color = ZoraThemeColors.text, fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.Black)
                    Text("Ikuti skor, siaran, kompetisi, dan berita sepak bola dari satu layar.", color = ZoraThemeColors.muted, fontSize = 15.sp, lineHeight = 21.sp)
                }
                Column(Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvDashboardAction("LIVE SCORE", "Pantau pertandingan", Icons.Default.SportsSoccer) { onNavigate(1) }
                    TvDashboardAction("SIARAN LANGSUNG", "Tonton kanal pilihan", Icons.Default.PlayCircle) { onNavigate(2) }
                    TvDashboardAction("KOMPETISI & LIGA", "Klasemen dan tim", Icons.Default.EmojiEvents) { onNavigate(4) }
                    TvDashboardAction("BERITA TERBARU", "Update sepak bola", Icons.Default.Newspaper) { onNavigate(6) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("MATCH CENTER", color = ZoraThemeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Skor pertandingan", color = ZoraThemeColors.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { onNavigate(1) }) {
                    Text("LIHAT SEMUA", color = ZoraThemeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.ArrowForward, null, tint = ZoraThemeColors.accent)
                }
            }
        }
        item { LiveMatchSection(showHeader = false, matchLimit = 8, enableSearch = false) }
    }
}

@Composable
private fun TvDashboardAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "tvDashboardActionScale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().height(76.dp).scale(scale),
        shape = RoundedCornerShape(17.dp),
        color = if (focused) ZoraThemeColors.panelLight else ZoraThemeColors.panel,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (focused) ZoraThemeColors.accent else ZoraThemeColors.border)
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = ZoraThemeColors.accent, modifier = Modifier.size(27.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = ZoraThemeColors.text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = ZoraThemeColors.muted, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = ZoraThemeColors.muted)
        }
    }
}
