
package com.zora.sports

import android.content.pm.ActivityInfo
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private val Navy get() = ZoraThemeColors.background
private val Panel get() = ZoraThemeColors.panel
private val PanelLight get() = ZoraThemeColors.panelLight
private val Cyan get() = ZoraThemeColors.accent
private val Muted get() = ZoraThemeColors.muted
private val White get() = ZoraThemeColors.text

private const val WHATSAPP_CHANNEL =
    "https://whatsapp.com/channel/0029Vb9PO5tEAKWNW4GCQd1b"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        UpdateNotificationHelper.createChannel(this)
        if (UpdateNotificationHelper.isEnabled(this)) {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .subscribeToTopic("zorasports_updates")
        }

        val uiMode = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_TYPE_MASK
        val isAndroidTv =
            uiMode == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEVISION)
        if (isAndroidTv) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        setContent {
            if (isAndroidTv) ZoraSportsTvApp() else ZoraSportsApp()
        }
    }
}

data class AppTab(
    val title: String,
    val icon: ImageVector
)

@Composable
fun ZoraSportsApp() {
    val activity = LocalContext.current as ComponentActivity

    // Sinkronisasi jadwal Firebase untuk pengingat lokal.
    NotificationScheduleSync()

    val themePrefs = remember {
        activity.getSharedPreferences(
            "zora_theme_settings",
            android.content.Context.MODE_PRIVATE
        )
    }

    var lightMode by remember {
        mutableStateOf(themePrefs.getBoolean("light_mode", false))
    }
    var neoBrutalism by remember {
        mutableStateOf(themePrefs.getBoolean("neo_brutalism", false))
    }

    SideEffect {
        ZoraThemeColors.isLight = lightMode
        ZoraThemeColors.isNeoBrutalism = neoBrutalism

        val barColor = when {
            neoBrutalism -> android.graphics.Color.rgb(255, 230, 109)
            lightMode -> android.graphics.Color.rgb(244, 247, 250)
            else -> android.graphics.Color.rgb(7, 19, 33)
        }

        activity.window.statusBarColor = barColor
        activity.window.navigationBarColor = barColor

        val bars = WindowInsetsControllerCompat(
            activity.window,
            activity.window.decorView
        )

        bars.isAppearanceLightStatusBars = lightMode
        bars.isAppearanceLightNavigationBars = lightMode
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            kotlinx.coroutines.delay(900)
            isRefreshing = false
        }
    }
    var fullscreen by remember { mutableStateOf(false) }
    var showHamburger by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var extraPage by remember { mutableStateOf("") }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2200)
        showSplash = false
    }

    // Popup baru dipasang setelah splash screen benar-benar selesai.
    if (!showSplash) {
        AppUpdateNotice()
    }

    fun toggleFullscreen() {
        fullscreen = !fullscreen

        activity.requestedOrientation =
            if (fullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

        WindowCompat.setDecorFitsSystemWindows(
            activity.window,
            !fullscreen
        )

        val controller = WindowInsetsControllerCompat(
            activity.window,
            activity.window.decorView
        )

        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat
                    .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(
        enabled = showHamburger ||
            showNotifications ||
            extraPage.isNotEmpty() ||
            fullscreen
    ) {
        when {
            showHamburger -> showHamburger = false
            showNotifications -> showNotifications = false
            extraPage.isNotEmpty() -> extraPage = ""
            fullscreen -> toggleFullscreen()
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity.requestedOrientation =
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

            WindowCompat.setDecorFitsSystemWindows(
                activity.window,
                true
            )

            WindowInsetsControllerCompat(
                activity.window,
                activity.window.decorView
            ).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val tabs = listOf(
        AppTab("Beranda", Icons.Default.Home),
        AppTab("Live", Icons.Default.SportsSoccer),
        AppTab("Siaran", Icons.Default.PlayCircle),
        AppTab("Liga", Icons.Default.EmojiEvents),
        AppTab("News", Icons.Default.Newspaper)
    )

    MaterialTheme(
        colorScheme = if (lightMode || neoBrutalism) {
            lightColorScheme(
                primary = ZoraThemeColors.accent,
                background = ZoraThemeColors.background,
                surface = ZoraThemeColors.panel,
                surfaceVariant = ZoraThemeColors.panelLight,
                onBackground = ZoraThemeColors.text,
                onSurface = ZoraThemeColors.text,
                onSurfaceVariant = ZoraThemeColors.muted,
                outline = ZoraThemeColors.border,
                surfaceTint = ZoraThemeColors.accent,
                inverseSurface = Color(0xFF182B3A),
                inverseOnSurface = Color(0xFFF4FAFF)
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
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Navy,
            bottomBar = {
                if (
                    !fullscreen &&
                    extraPage.isEmpty() &&
                    !showNotifications
                ) {
                    LiquidGlassNavigationBar(
                        tabs = tabs,
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it }
                    )
                }
            }
        ) { padding ->

            val pageModifier =
                if (fullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .padding(padding)
                        .fillMaxSize()
                }

            val pageKey = when {
                extraPage.isNotEmpty() -> "extra:$extraPage"
                showNotifications -> "notifications"
                else -> "tab:$selectedTab"
            }
            val targetPage = pageKey
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (!isRefreshing) {
                        isRefreshing = true
                        refreshKey++
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
            key(refreshKey) {
            when {
                targetPage == "extra:PREDIKSI" -> {
                    CommunityPredictionsPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }

                targetPage == "extra:LIVE CHAT" -> {
                    CommunityLiveChatPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }

                targetPage == "extra:RATING PEMAIN" -> {
                    PlayerRatingsPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }

                targetPage == "extra:RUANG MUSIC" -> {
                    RuangMusicPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }

                targetPage == "extra:DUKUNGAN" -> {
                    SupportPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }

                targetPage == "extra:INFO APK" -> {
                    AppInfoPage(
                        modifier = pageModifier,
                        onBack = { extraPage = "" }
                    )
                }


                targetPage == "notifications" -> {
                    NotificationsScreen(
                        modifier = pageModifier,
                        onBack = {
                            showNotifications = false
                        }
                    )
                }

                else -> {
                    val targetTab = targetPage.removePrefix("tab:").toIntOrNull() ?: selectedTab
                    when (targetTab) {
                        0 -> HomeScreen(
                            modifier = pageModifier,
                            onNavigate = { selectedTab = it },
                            onFullscreen = { toggleFullscreen() },
                            fullscreen = fullscreen,
                            onMenuClick = {
                                showHamburger = true
                            },
                            onNotificationsClick = {
                                showNotifications = true
                            },
                            onPredictions = { extraPage = "PREDIKSI" },
                            onCommunityChat = { extraPage = "LIVE CHAT" }
                        )

                        1 -> MatchPage(
                            title = "SKOR LANGSUNG",
                            description =
                                "Pantau pertandingan yang sedang berlangsung.",
                            modifier = pageModifier,
                            matchLimit = 12
                        )

                        2 -> UpdateAwareStreamScreen(
                            modifier = pageModifier
                        )

                        3 -> LeaguePage(modifier = pageModifier)
                        4 -> FootballNewsPage(modifier = pageModifier)
                    }
                }
            }
            }
            }
        }

        if (showSplash) {
            ZoraSplashScreen()
        }
        }
    }

    if (showHamburger) {
        HamburgerMenu(
            onDismiss = { showHamburger = false },
            onSupport = {
                showHamburger = false
                extraPage = "DUKUNGAN"
            },
            onInfo = {
                showHamburger = false
                extraPage = "INFO APK"
            },
            onPredictions = {
                showHamburger = false
                extraPage = "PREDIKSI"
            },
            onCommunityChat = {
                showHamburger = false
                extraPage = "LIVE CHAT"
            },
            onPlayerRatings = {
                showHamburger = false
                extraPage = "RATING PEMAIN"
            },
            onRuangMusic = {
                showHamburger = false
                extraPage = "RUANG MUSIC"
            },
            lightMode = lightMode,
            neoBrutalism = neoBrutalism,
            onThemeChange = {
                lightMode = it
                neoBrutalism = false
                themePrefs.edit().putBoolean("light_mode", it).putBoolean("neo_brutalism", false).apply()
            },
            onNeoBrutalism = {
                neoBrutalism = it
                if (it) lightMode = true
                themePrefs.edit().putBoolean("neo_brutalism", it).putBoolean("light_mode", true).apply()
            }
        )
    }
}



@Composable
private fun ZoraSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF071321))
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_zorasports_logo),
            contentDescription = "Logo ZORASPORTS",
            modifier = Modifier
                .size(164.dp)
                .align(Alignment.Center),
            contentScale = ContentScale.Fit
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 54.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "ALPHA",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
            Text(
                text = BuildConfig.VERSION_NAME,
                color = Color(0xFF91A4B8),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.5.sp
            )
        }
    }
}
@Composable
fun LiquidGlassNavigationBar(
    tabs: List<AppTab>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val view = LocalView.current
    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var dragCenterPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var pendingTab by remember { mutableIntStateOf(selectedTab) }
    val slotWidthPx = rowWidthPx / tabs.size
    val insetPx = with(density) { 3.dp.toPx() }
    val targetCenter = slotWidthPx * (selectedTab + 0.5f)
    val animatedCenter by animateFloatAsState(
        targetValue = targetCenter,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 390f),
        label = "floating_dock_indicator"
    )
    val indicatorCenter = if (isDragging) dragCenterPx else animatedCenter
    val activeShape = RoundedCornerShape(28.dp)
    val dockShape = RoundedCornerShape(34.dp)
    val activeTint = if (ZoraThemeColors.isLight) Color(0xFF075C79) else Color(0xFFF5FBFF)
    val idleTint = if (ZoraThemeColors.isLight) Color(0xFF607786) else Color(0xFFB1C1CD)
    val bubbleScale by animateFloatAsState(
        targetValue = if (isDragging) 1.10f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "dock_bubble_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 13.dp, vertical = 7.dp)
            .shadow(
                elevation = 20.dp,
                shape = dockShape,
                ambientColor = Cyan.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(dockShape)
            .background(
                Brush.linearGradient(
                    if (ZoraThemeColors.isLight) {
                        listOf(Color(0xEFFFFFFF), Color(0xE8E6F0F5), Color(0xF7FFFFFF))
                    } else {
                        listOf(Color(0xB91A2029), Color(0xD90B111B), Color(0xC91C2632))
                    }
                )
            )
            .border(
                1.dp,
                if (ZoraThemeColors.isLight) Color.White.copy(alpha = 0.88f)
                else Color(0xFFB8D9EA).copy(alpha = 0.32f),
                dockShape
            )
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (indicatorCenter - slotWidthPx / 2f + insetPx).roundToInt(),
                        with(density) { 3.dp.roundToPx() }
                    )
                }
                .size(
                    width = with(density) { (slotWidthPx - insetPx * 2f).coerceAtLeast(0f).toDp() },
                    height = 54.dp
                )
                .graphicsLayer {
                    scaleX = bubbleScale
                    scaleY = bubbleScale
                }
                .shadow(
                    elevation = if (isDragging) 17.dp else 10.dp,
                    shape = activeShape,
                    ambientColor = Cyan.copy(alpha = if (isDragging) 0.38f else 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.16f)
                )
                .clip(activeShape)
                .background(
                    Brush.linearGradient(
                        if (ZoraThemeColors.isLight) {
                            listOf(Color(0xFFF5FCFF), Color(0xFFDDEFF6), Color(0xFFF9FDFF))
                        } else {
                            listOf(Color(0x774B7892), Color(0x66405D76), Color(0x775B6680))
                        }
                    )
                )
                .border(
                    width = if (isDragging) 1.4.dp else 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Cyan.copy(alpha = if (isDragging) 0.95f else 0.72f),
                            Color.White.copy(alpha = 0.48f),
                            Color(0xFF8B9DFF).copy(alpha = 0.42f),
                            Cyan.copy(alpha = 0.64f)
                        )
                    ),
                    shape = activeShape
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .onSizeChanged {
                    rowWidthPx = it.width.toFloat()
                    if (!isDragging) dragCenterPx = slotWidthPx * (selectedTab + 0.5f)
                }
                .pointerInput(tabs.size) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val width = size.width.toFloat()
                            val slot = width / tabs.size
                            isDragging = true
                            dragCenterPx = start.x
                                .coerceIn(slot / 2f, width - slot / 2f)
                            pendingTab = (dragCenterPx / slotWidthPx)
                                .toInt()
                                .coerceIn(0, tabs.lastIndex)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            val width = size.width.toFloat()
                            val slot = width / tabs.size
                            if (width > 0f && slot > 0f) {
                                dragCenterPx = (dragCenterPx + amount.x)
                                    .coerceIn(slot / 2f, width - slot / 2f)
                                pendingTab = (dragCenterPx / slot)
                                    .toInt()
                                    .coerceIn(0, tabs.lastIndex)
                            }
                        },
                        onDragEnd = {
                            val committedTab = pendingTab
                            isDragging = false
                            onTabSelected(committedTab)
                        },
                        onDragCancel = {
                            isDragging = false
                            pendingTab = selectedTab
                            dragCenterPx = slotWidthPx * (selectedTab + 0.5f)
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val active = selectedTab == index
                val tint by animateColorAsState(
                    targetValue = if (active) activeTint else idleTint,
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "dock_tint_$index"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (active) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 430f),
                    label = "dock_icon_scale_$index"
                )
                val interactionSource = remember(index) { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (active) 1.025f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
                    label = "dock_press_$index"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(activeShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.foundation.LocalIndication.current
                        ) {
                            if (!active) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onTabSelected(index)
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title,
                        tint = tint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                                translationY = if (active) -1.2f else 0f
                            }
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.title,
                        color = tint,
                        fontSize = 9.sp,
                        letterSpacing = 0.1.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun HamburgerMenu(
    onDismiss: () -> Unit,
    onSupport: () -> Unit,
    onInfo: () -> Unit,
    onPredictions: () -> Unit,
    onCommunityChat: () -> Unit,
    onPlayerRatings: () -> Unit,
    onRuangMusic: () -> Unit,
    lightMode: Boolean,
    neoBrutalism: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onNeoBrutalism: (Boolean) -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val panelScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.94f,
        animationSpec = tween(230, easing = FastOutSlowInEasing),
        label = "hamburger_glass_scale"
    )
    val panelAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(210),
        label = "hamburger_glass_alpha"
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 590.dp)
                .graphicsLayer {
                    scaleX = panelScale
                    scaleY = panelScale
                    alpha = panelAlpha
                }
                .shadow(22.dp, RoundedCornerShape(28.dp), ambientColor = Cyan.copy(alpha = 0.24f))
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            ZoraThemeColors.panel.copy(alpha = 0.99f),
                            ZoraThemeColors.background.copy(alpha = 0.97f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(Cyan.copy(alpha = 0.72f), ZoraThemeColors.border.copy(alpha = 0.75f), Cyan.copy(alpha = 0.28f))
                    ),
                    RoundedCornerShape(28.dp)
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ZORASPORTS", color = White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text("MENU APLIKASI", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup menu", tint = White)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 465.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("TAMPILAN APLIKASI", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !lightMode,
                        onClick = { onThemeChange(false) },
                        label = { Text("Gelap") },
                        leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Cyan,
                            selectedLabelColor = ZoraThemeColors.text,
                            selectedLeadingIconColor = ZoraThemeColors.text,
                            labelColor = White,
                            iconColor = Muted
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = lightMode,
                        onClick = { onThemeChange(true) },
                        label = { Text("Terang") },
                        leadingIcon = { Icon(Icons.Default.LightMode, contentDescription = null) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Cyan,
                            selectedLabelColor = ZoraThemeColors.text,
                            selectedLeadingIconColor = ZoraThemeColors.text,
                            labelColor = White,
                            iconColor = Muted
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                FilterChip(
                    selected = neoBrutalism,
                    onClick = { onNeoBrutalism(!neoBrutalism) },
                    label = { Text("Neo-Brutalism") },
                    leadingIcon = { Icon(Icons.Default.DashboardCustomize, contentDescription = null) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFFF8A65),
                        selectedLabelColor = Color(0xFF171717),
                        selectedLeadingIconColor = Color(0xFF171717),
                        labelColor = White,
                        iconColor = Muted
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = ZoraThemeColors.border.copy(alpha = 0.9f))
                MenuOption(
                    title = "KOMUNITAS · PREDIKSI SKOR",
                    subtitle = "Bagikan prediksi pertandingan bersama pengguna",
                    icon = Icons.Default.SportsScore,
                    onClick = onPredictions
                )
                MenuOption(
                    title = "KOMUNITAS · LIVE CHAT",
                    subtitle = "Ngobrol langsung dengan sesama suporter",
                    icon = Icons.Default.Chat,
                    onClick = onCommunityChat
                )
                MenuOption(
                    title = "RATING PEMAIN",
                    subtitle = "Lihat penilaian pemain dari statistik pertandingan",
                    icon = Icons.Default.Star,
                    onClick = onPlayerRatings
                )
                MenuOption(
                    title = "RUANG MUSIC",
                    subtitle = "Jelajahi musik dengan tampilan khusus ZORASPORTS",
                    icon = Icons.Default.MusicNote,
                    onClick = onRuangMusic
                )
                MenuOption(
                    title = "DUKUNG KAMI",
                    subtitle = "Dukung pengembangan ZORASPORTS",
                    icon = Icons.Default.Favorite,
                    onClick = onSupport
                )
                MenuOption(
                    title = "INFO APLIKASI",
                    subtitle = "Informasi aplikasi dan pengembang",
                    icon = Icons.Default.Info,
                    onClick = onInfo
                )
            }
        }
    }
}

@Composable
fun MenuOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(PanelLight)
            .clickable(onClick = onClick)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Cyan,
            modifier = Modifier.size(25.dp)
        )

        Spacer(Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(4.dp))

            Text(
                subtitle,
                color = Muted,
                fontSize = 10.sp
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Muted
        )
    }
}

@Composable
fun SupportPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    var showQr by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Navy),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            PageTopBar(
                title = "DUKUNGAN",
                onBack = onBack
            )
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "Dukung ZORASPORTS",
                    color = White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Dukungan sukarela untuk membantu pengembangan aplikasi.",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Panel)
                    .border(
                        1.dp,
                        Cyan.copy(alpha = 0.16f),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "QRIS DONASI",
                    color = Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Image(
                    painter = painterResource(id = R.drawable.qris),
                    contentDescription = "QRIS dukungan ZORA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White)
                        .clickable { showQr = true }
                        .padding(8.dp),
                    contentScale = ContentScale.Fit
                )

                Text(
                    "Tekan QRIS untuk memperbesar",
                    color = Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Scan QRIS, lalu masukkan nominal pembayaran sendiri di aplikasi pembayaran.",
                    color = Muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = Cyan,
                        modifier = Modifier.size(16.dp)
                    )

                    Text(
                        "Pastikan nama penerima benar sebelum membayar.",
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(17.dp))
                    .background(Panel)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "CARA BERDONASI",
                    color = White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                SupportStep("01", "Buka aplikasi pembayaran yang mendukung QRIS.")
                SupportStep("02", "Scan QRIS ZORASPORTS.")
                SupportStep("03", "Masukkan nominal yang ingin diberikan.")
                SupportStep("04", "Periksa penerima dan konfirmasi pembayaran.")
            }
        }

        item {
            Text(
                "DONASI BERSIFAT SUKARELA",
                color = Muted,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showQr) {
        Dialog(onDismissRequest = { showQr = false }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .clickable { showQr = false }
                    .padding(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.qris),
                    contentDescription = "QRIS ukuran besar",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
fun SupportStep(
    number: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(PanelLight),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                color = Cyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            description,
            color = Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
fun AppInfoPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val versionName = BuildConfig.VERSION_NAME

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Navy),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            PageTopBar(
                title = "INFO APLIKASI",
                onBack = onBack
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF153C55),
                                Color(0xFF102337)
                            )
                        )
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Image(
                    painter = painterResource(
                        id = R.drawable.ic_zorasports_logo
                    ),
                    contentDescription = "Logo ZORASPORTS",
                    modifier = Modifier
                        .size(65.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Fit
                )

                Text(
                    "ZORASPORTS",
                    color = White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )

                Text(
                    "SEPAK BOLA DALAM SATU APLIKASI",
                    color = Cyan,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InfoRow("Pengembang", "ZORA")

                HorizontalDivider(
                    color = ZoraThemeColors.border
                )

                InfoRow("Versi APK", versionName)

                HorizontalDivider(
                    color = ZoraThemeColors.border
                )

                InfoRow("Package", "com.zora.sports")
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Panel)
                    .padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Radio,
                        contentDescription = null,
                        tint = Cyan
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "SALURAN WHATSAPP",
                            color = White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Pengumuman dan pembaruan ZORASPORTS.",
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                }

                Button(
                    onClick = {
                        uriHandler.openUri(WHATSAPP_CHANNEL)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Cyan,
                        contentColor = Navy
                    ),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(
                        Icons.Default.OpenInNew,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        "BUKA SALURAN WHATSAPP",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Text(
                "ZORASPORTS © ZORA",
                color = Muted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = Muted,
            fontSize = 12.sp
        )

        Text(
            value,
            color = White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PageTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onBack,
            color = Panel,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = "Kembali",
                tint = Cyan,
                modifier = Modifier.padding(11.dp)
            )
        }

        Spacer(Modifier.width(13.dp))

        Text(
            title,
            color = White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNavigate: (Int) -> Unit,
    onFullscreen: () -> Unit,
    fullscreen: Boolean,
    onMenuClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onPredictions: () -> Unit = {},
    onCommunityChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("zora_home_preferences", android.content.Context.MODE_PRIVATE) }
    val availableLeagues = remember {
        listOf(
            "Premier League" to "39", "La Liga" to "140",
            "Serie A" to "135", "Bundesliga" to "78",
            "Ligue 1" to "61", "UEFA Champions League" to "2",
            "UEFA Europa League" to "3", "Saudi Pro League" to "307",
            "Liga 1 Indonesia" to "274"
        )
    }
    var selectedLeagues by remember {
        mutableStateOf(prefs.getStringSet("leagues", emptySet())?.toSet() ?: emptySet())
    }
    var favoriteClubsText by remember { mutableStateOf(prefs.getString("favorite_clubs", "") ?: "") }
    var feedMode by remember { mutableStateOf(prefs.getString("feed_mode", "all") ?: "all") }
    var showPreferences by remember { mutableStateOf(false) }

    if (showPreferences) {
        AlertDialog(
            onDismissRequest = { showPreferences = false },
            containerColor = Panel,
            title = { Text("Preferensi Beranda", color = White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("PILIH LIGA", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Kosongkan pilihan untuk menampilkan semua liga.", color = Muted, fontSize = 11.sp)
                    availableLeagues.forEach { (name, id) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = id in selectedLeagues,
                                onCheckedChange = { checked ->
                                    selectedLeagues = if (checked) selectedLeagues + id else selectedLeagues - id
                                },
                                colors = CheckboxDefaults.colors(checkedColor = Cyan)
                            )
                            Text(name, color = White, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(color = ZoraThemeColors.border)
                    Text("URUTAN PERTANDINGAN", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all" to "Normal", "random" to "Acak", "favorite" to "Tim favorit").forEach { (value, label) ->
                            FilterChip(
                                selected = feedMode == value,
                                onClick = { feedMode = value },
                                label = { Text(label, fontSize = 10.sp) }
                            )
                        }
                    }
                    Text("TIM FAVORIT", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    OutlinedTextField(
                        value = favoriteClubsText,
                        onValueChange = { favoriteClubsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Contoh: Arsenal, Barcelona, Persib", fontSize = 11.sp) },
                        supportingText = { Text("Pisahkan nama klub dengan koma.", fontSize = 10.sp) },
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit()
                        .putStringSet("leagues", selectedLeagues)
                        .putString("favorite_clubs", favoriteClubsText)
                        .putString("feed_mode", feedMode)
                        .apply()
                    showPreferences = false
                }) { Text("SIMPAN", color = Cyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showPreferences = false }) { Text("BATAL", color = Muted) }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Navy),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        item {
            Header(
                onFullscreen = onFullscreen,
                fullscreen = fullscreen,
                onMenuClick = onMenuClick,
                onNotificationsClick = onNotificationsClick
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "PUSAT PERTANDINGAN",
                        color = Cyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Skor hari ini",
                            color = White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            onClick = { showPreferences = true },
                            shape = RoundedCornerShape(8.dp),
                            color = PanelLight,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ZoraThemeColors.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = Cyan, modifier = Modifier.size(12.dp))
                                Text("ATUR", color = Cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                TextButton(onClick = { onNavigate(1) }) {
                    Text("SEMUA SKOR", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Icon(
                        Icons.Default.ArrowForward,
                        null,
                        tint = Cyan,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        item {
            LiveMatchSection(
                showHeader = false,
                matchLimit = 10,
                enableSearch = true,
                selectedLeagueIds = selectedLeagues,
                favoriteClubNames = favoriteClubsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                feedMode = feedMode
            )
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = ZoraThemeColors.border)
                Spacer(Modifier.height(4.dp))
                Text(
                    "DIDUKUNG OLEH",
                    color = Muted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_zoraft),
                        contentDescription = "Logo ZORFT FT CS PEPENG",
                        modifier = Modifier.width(126.dp).height(84.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(14.dp))
                    Image(
                        painter = painterResource(R.drawable.logo_zorastore),
                        contentDescription = "Logo ZORA STORE",
                        modifier = Modifier.size(84.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeShortcut(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(11.dp), color = PanelLight,
        border = androidx.compose.foundation.BorderStroke(1.dp, ZoraThemeColors.border),
        modifier = Modifier.height(38.dp)) {
        Row(Modifier.padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = Cyan, modifier = Modifier.size(15.dp))
            Text(label, color = White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MatchPage(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    matchLimit: Int? = null,
    enableSearch: Boolean = true
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(Navy),
        contentPadding = PaddingValues(horizontal = 17.dp, vertical = 17.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("ZORA SPORTS  /  MATCH CENTER", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(title, color = White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                Text(description, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(22.dp).clip(CircleShape).background(Cyan))
                Spacer(Modifier.width(9.dp))
                Text("UPDATE PERTANDINGAN", color = White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
            }
        }
        item {
            LiveMatchSection(
                showHeader = false,
                matchLimit = matchLimit,
                enableSearch = enableSearch
            )
        }
    }
}

@Composable
fun LeaguePage(modifier: Modifier = Modifier) {
    StandingsSection(modifier = modifier)
}

@Composable
fun FavoritePage(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(Navy).padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(27.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF18364D), Panel, Color(0xFF111D30))
                    )
                )
                .border(1.dp, Cyan.copy(alpha = 0.20f), RoundedCornerShape(27.dp))
                .padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(Cyan.copy(alpha = 0.12f))
                    .border(1.dp, Cyan.copy(alpha = 0.22f), RoundedCornerShape(25.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Cyan, modifier = Modifier.size(37.dp))
            }
            Text(
                "YOUR CLUBS",
                color = Cyan,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                "TIM FAVORIT",
                color = White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "Belum ada tim favorit yang tersimpan. Area ini akan menjadi tempat untuk mengikuti klub pilihanmu.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.padding(top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = Cyan, modifier = Modifier.size(15.dp))
                Text("PILIH TIM DARI HALAMAN LIGA", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
            }
        }
    }
}

@Composable
fun InfoCard(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(Panel)
            .border(
                1.dp,
                ZoraThemeColors.border.copy(alpha = 0.5f),
                RoundedCornerShape(17.dp)
            )
            .padding(16.dp)
    ) {
        Text(
            title,
            color = Cyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(7.dp))

        Text(
            description,
            color = Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun Header(
    onFullscreen: () -> Unit,
    fullscreen: Boolean,
    onMenuClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_zorasports_logo),
            contentDescription = "Logo ZORASPORTS",
            modifier = Modifier
                .size(42.dp)
                .align(Alignment.CenterStart),
            contentScale = ContentScale.Fit
        )
        Text(
            text = "ZORASPORTS",
            color = White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.4.sp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 50.dp)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNotificationsClick) {
                Icon(Icons.Default.NotificationsNone, contentDescription = "Notifikasi", tint = White)
            }
            IconButton(onClick = onFullscreen) {
                Icon(
                    if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = "Layar penuh",
                    tint = White
                )
            }
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = White)
            }
        }
    }
}
