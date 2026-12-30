package com.zora.sports

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.pm.PackageInfoCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.delay
import java.util.Locale

private data class PublicAppRelease(
    val versionCode: Long = 0L,
    val versionName: String = "",
    val apkUrl: String = "",
    val notes: String = "",
    val minimumVersionCode: Long = 0L,
    val updatedAt: Long = 0L
)

private object PublicAppReleaseSource {
    private val reference = FirebaseDatabase.getInstance(
        "https://zorasports-cf452-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).getReference("appRelease")

    fun listen(
        onData: (PublicAppRelease?) -> Unit,
        onError: () -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onData(snapshot.getValue(PublicAppRelease::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                onError()
            }
        }
        reference.addValueEventListener(listener)
        return listener
    }

    fun remove(listener: ValueEventListener) {
        reference.removeEventListener(listener)
    }
}

@Composable
fun AppUpdateNotice() {
    AnnouncementNotice()
}

private data class PublicAnnouncement(
    val information: String = "",
    val description: String = "",
    val link: String = "",
    val versionName: String = "",
    val minimumVersionCode: Long = 0L,
    val updatedAt: Long = 0L,
    val published: Boolean = false,
    val popupEnabled: Boolean = true
)

private object PublicAnnouncementSource {
    private val reference = FirebaseDatabase.getInstance(
        "https://zorasports-cf452-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).getReference("announcement")

    fun listen(
        onData: (PublicAnnouncement?) -> Unit,
        onError: () -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onData(snapshot.getValue(PublicAnnouncement::class.java))
            }

            override fun onCancelled(error: DatabaseError) {
                onError()
            }
        }
        reference.addValueEventListener(listener)
        return listener
    }

    fun remove(listener: ValueEventListener) {
        reference.removeEventListener(listener)
    }
}

@Composable
private fun AnnouncementNotice() {
    val context = LocalContext.current
    val isLight = ZoraThemeColors.isLight
    val installedVersionCode = remember {
        runCatching {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            )
        }.getOrDefault(0L)
    }
    val installedVersionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Versi terpasang"
        }.getOrDefault("Versi terpasang")
    }
    var announcement by remember { mutableStateOf<PublicAnnouncement?>(null) }
    var release by remember { mutableStateOf<PublicAppRelease?>(null) }
    var shownAt by remember { mutableStateOf(0L) }
    var announcementShownAt by remember { mutableStateOf(0L) }
    var announcementLoaded by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var popupEntered by remember { mutableStateOf(false) }
    var activeDownloadId by remember { mutableStateOf<Long?>(null) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadedBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(-1L) }
    var downloadSpeed by remember { mutableStateOf(0L) }
    var downloadMessage by remember { mutableStateOf("") }

    LaunchedEffect(activeDownloadId) {
        val id = activeDownloadId ?: return@LaunchedEffect
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        var previousBytes = 0L
        var previousTime = System.currentTimeMillis()
        while (activeDownloadId == id) {
            var finished = false
            var failed = false
            manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    downloadedBytes = soFar.coerceAtLeast(0L)
                    totalBytes = total
                    downloadProgress = if (total > 0L) ((soFar * 100L) / total).toInt().coerceIn(0, 100) else 0
                    val now = System.currentTimeMillis()
                    val elapsed = now - previousTime
                    if (elapsed >= 900L) {
                        downloadSpeed = (((soFar - previousBytes).coerceAtLeast(0L) * 1000L) / elapsed).coerceAtLeast(0L)
                        previousBytes = soFar
                        previousTime = now
                    }
                    finished = status == DownloadManager.STATUS_SUCCESSFUL
                    failed = status == DownloadManager.STATUS_FAILED
                    if (failed) {
                        val reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val reason = if (reasonIndex >= 0) cursor.getInt(reasonIndex) else 0
                        downloadMessage = "Unduhan gagal (kode $reason). Periksa koneksi atau link APK."
                    }
                } else failed = true
            } ?: run { failed = true }
            if (finished) {
                downloadProgress = 100
                downloadedBytes = totalBytes.takeIf { it > 0L } ?: downloadedBytes
                downloadMessage = "Unduhan selesai. Membuka pemasang APK…"
                val apkUri = manager.getUriForDownloadedFile(id)
                if (apkUri != null) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(apkUri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        })
                    }.onFailure { downloadMessage = "APK selesai diunduh, tetapi pemasang tidak dapat dibuka." }
                } else downloadMessage = "Unduhan selesai, tetapi file APK tidak ditemukan."
                activeDownloadId = null
                break
            }
            if (failed) {
                downloadMessage = "Unduhan gagal. Periksa koneksi lalu coba lagi."
                activeDownloadId = null
                break
            }
            delay(500)
        }
    }

    DisposableEffect(Unit) {
        val announcementListener = PublicAnnouncementSource.listen(
            onData = { announcement = it; announcementLoaded = true },
            onError = { /* Keep the update notice hidden if Firebase is unavailable. */ }
        )
        val releaseListener = PublicAppReleaseSource.listen(
            onData = { release = it },
            onError = { /* The announcement source remains available as fallback. */ }
        )
        onDispose {
            PublicAnnouncementSource.remove(announcementListener)
            PublicAppReleaseSource.remove(releaseListener)
        }
    }

    val releaseNotice = release?.takeIf {
        it.versionCode > installedVersionCode && it.apkUrl.isNotBlank()
    }?.let {
        PublicAnnouncement(
            information = "",
            description = it.notes,
            link = it.apkUrl,
            versionName = it.versionName,
            minimumVersionCode = it.versionCode,
            updatedAt = it.updatedAt,
            published = true,
            popupEnabled = true
        )
    }
    fun versionParts(value: String): List<Int> =
        Regex("\\d+").findAll(value).mapNotNull { it.value.toIntOrNull() }.toList()

    fun installedAtLeast(target: String): Boolean {
        val installed = versionParts(installedVersionName)
        val announced = versionParts(target)
        if (installed.isEmpty() || announced.isEmpty()) return false
        for (index in 0 until maxOf(installed.size, announced.size)) {
            val currentPart = installed.getOrElse(index) { 0 }
            val targetPart = announced.getOrElse(index) { 0 }
            if (currentPart != targetPart) return currentPart > targetPart
        }
        return true
    }

    val publicAnnouncement = announcement?.takeIf {
        it.published && it.popupEnabled && it.information.isNotBlank()
    }
    val current = releaseNotice?.takeIf { !installedAtLeast(it.versionName) }
    val showAnnouncement = announcementLoaded && publicAnnouncement != null &&
        publicAnnouncement.updatedAt > announcementShownAt

    LaunchedEffect(current?.minimumVersionCode, current?.updatedAt, showAnnouncement, publicAnnouncement?.updatedAt) {
        expanded = false
        popupEntered = false
        if (showAnnouncement || current != null) {
            delay(90)
            popupEntered = true
        }
    }
    val popupScale by animateFloatAsState(if (popupEntered) 1f else 0.94f, tween(360), label = "announcement_glass_scale")
    val popupAlpha by animateFloatAsState(if (popupEntered) 1f else 0f, tween(300), label = "announcement_glass_alpha")
    val popupOffset by androidx.compose.animation.core.animateDpAsState(
        if (popupEntered) 0.dp else (-14).dp,
        tween(360),
        label = "announcement_glass_offset"
    )

    if (showAnnouncement && publicAnnouncement != null) {
        val panel = ZoraThemeColors.panel
        val accent = Color(0xFF79D9F4)
        val panelInner = if (isLight) Color(0xFFEAF2F8) else Color(0xFF0D2033)
        Dialog(
            onDismissRequest = { announcementShownAt = publicAnnouncement.updatedAt },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(top = 28.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .graphicsLayer {
                            scaleX = popupScale
                            scaleY = popupScale
                            alpha = popupAlpha
                            translationY = popupOffset.toPx()
                        }
                        .shadow(26.dp, RoundedCornerShape(22.dp), ambientColor = accent.copy(alpha = 0.30f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(
                            Color(0xD91A344B),
                            panel.copy(alpha = 0.88f),
                            ZoraThemeColors.background.copy(alpha = 0.82f)
                        )))
                        .border(1.dp, Brush.linearGradient(listOf(
                            Color.White.copy(alpha = 0.48f),
                            accent.copy(alpha = 0.62f),
                            Color.White.copy(alpha = 0.12f)
                        )), RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            painter = painterResource(R.drawable.ic_zorasports_logo),
                            contentDescription = "Logo ZORASPORTS",
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Text("INFORMASI", color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.weight(1f))
                        Text("ZORASPORTS", color = ZoraThemeColors.text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(publicAnnouncement.information, color = ZoraThemeColors.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (publicAnnouncement.description.isNotBlank()) {
                        Text(
                            publicAnnouncement.description,
                            color = if (isLight) Color(0xFF30475A) else Color(0xFFDCEAF5),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "TUTUP",
                        color = if (isLight) Color(0xFF087F9A) else accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(9.dp))
                            .background(panelInner).clickable { announcementShownAt = publicAnnouncement.updatedAt }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (!showAnnouncement && current != null && current.updatedAt > shownAt) {
        val panel = ZoraThemeColors.panel
        val panelInner = if (isLight) Color(0xFFEAF2F8) else Color(0xFF0D2033)
        val title = ZoraThemeColors.text
        val body = if (isLight) Color(0xFF30475A) else Color(0xFFDCEAF5)
        val muted = if (isLight) Color(0xFF63798B) else Color(0xFFAFC2D3)
        val accent = Color(0xFF79D9F4)
        val outline = ZoraThemeColors.border

        Dialog(
            onDismissRequest = { shownAt = current.updatedAt },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = true
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.91f)
                    .graphicsLayer {
                        scaleX = popupScale
                        scaleY = popupScale
                        alpha = popupAlpha
                    }
                    .shadow(22.dp, RoundedCornerShape(28.dp), ambientColor = accent.copy(alpha = 0.24f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(panel.copy(alpha = 0.99f), ZoraThemeColors.background.copy(alpha = 0.97f))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.72f), outline.copy(alpha = 0.75f), accent.copy(alpha = 0.28f))
                        ),
                        RoundedCornerShape(28.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_zorasports_logo),
                        contentDescription = "Logo ZORASPORTS",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Text(
                        "ZORASPORTS",
                        color = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Apa yang baru?",
                        color = if (isLight) Color(0xFF087F9A) else accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Catatan selalu berasal dari satu rilis aktif; versi baru mengganti seluruh catatan lama.
                    val updateNotes = remember(current.minimumVersionCode, current.updatedAt, current.description) {
                        current.description.lineSequence()
                            .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                            .filter { it.isNotBlank() }
                            .filterNot { it.equals("Apa yang baru?", ignoreCase = true) || it.equals("## Apa yang baru?", ignoreCase = true) }
                            .distinct().toList()
                            .ifEmpty { listOf("Pembaruan ZORASPORTS tersedia.") }
                    }
                    val visibleNotes = if (expanded) updateNotes else updateNotes.take(3)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
    
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .animateContentSize()
                                .heightIn(max = 220.dp)
                                .background(panelInner, RoundedCornerShape(14.dp))
                                .padding(horizontal = 13.dp, vertical = 12.dp)
                                .then(
                                    if (expanded) Modifier.verticalScroll(rememberScrollState())
                                    else Modifier
                                ),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            visibleNotes.forEach { note ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.Top) {
                                    Text("•", color = accent, fontWeight = FontWeight.Bold)
                                    Text(note, color = body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        if (updateNotes.size > 3) {
                            Text(if (expanded) "Lebih sedikit  ▲" else "Selengkapnya  ▼", color = if (isLight) Color(0xFF087F9A) else accent, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(panelInner).clickable { expanded = !expanded }.padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                    if (current.versionName.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = panelInner
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 11.dp, horizontal = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("VERSI APLIKASI", color = muted, style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "$installedVersionName   →   ${current.versionName}",
                                    color = title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (activeDownloadId != null || downloadMessage.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(panelInner, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (activeDownloadId != null) {
                                val downloadedMb = downloadedBytes / (1024.0 * 1024.0)
                                val totalMb = totalBytes / (1024.0 * 1024.0)
                                val speedMb = downloadSpeed / (1024.0 * 1024.0)
                                val remainingBytes = (totalBytes - downloadedBytes).coerceAtLeast(0L)
                                val etaSeconds = if (downloadSpeed > 0L && totalBytes > 0L) remainingBytes / downloadSpeed else -1L
                                Text(
                                    if (totalBytes > 0L) "Mengunduh  ${String.format(Locale.US, "%.2f", downloadedMb)} / ${String.format(Locale.US, "%.2f", totalMb)} MB  •  $downloadProgress%"
                                    else "Mengunduh  ${String.format(Locale.US, "%.2f", downloadedMb)} MB",
                                    color = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    buildString {
                                        append(String.format(Locale.US, "%.2f MB/s", speedMb))
                                        if (etaSeconds >= 0L) append("  •  sisa ${etaSeconds / 60}m ${etaSeconds % 60}s")
                                        else append("  •  menghitung kecepatan…")
                                    },
                                    color = muted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress / 100f },
                                        modifier = Modifier.fillMaxWidth().height(7.dp),
                                        color = accent,
                                        trackColor = outline.copy(alpha = 0.35f)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(7.dp),
                                        color = accent,
                                        trackColor = outline.copy(alpha = 0.35f)
                                    )
                                }
                            } else {
                                Text(
                                    downloadMessage,
                                    color = body,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (current.link.startsWith("https://")) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { context.startActivity(intent) }
                                    .onFailure {
                                        Toast.makeText(context, "Pengaturan izin tidak dapat dibuka.", Toast.LENGTH_SHORT).show()
                                    }
                            } else {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isLight) Color(0xFF087F9A) else Color(0xFFB9EDFF)
                        )
                    ) {
                        Text("Izinkan Pembaruan", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val url = current.link.trim()
                            if (activeDownloadId != null) {
                                Toast.makeText(context, "Unduhan sedang berlangsung.", Toast.LENGTH_SHORT).show()
                            } else if (!url.startsWith("https://")) {
                                Toast.makeText(context, "Link APK HTTPS belum tersedia.", Toast.LENGTH_SHORT).show()
                            } else if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                !context.packageManager.canRequestPackageInstalls()
                            ) {
                                Toast.makeText(context, "Izinkan pemasangan APK dari ZORASPORTS terlebih dahulu.", Toast.LENGTH_LONG).show()
                                runCatching {
                                    context.startActivity(Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${context.packageName}")
                                    ))
                                }
                            } else {
                                runCatching {
                                    val request = DownloadManager.Request(Uri.parse(url))
                                        .setTitle("Pembaruan ZORASPORTS ${current.versionName}")
                                        .setDescription("Mengunduh APK pembaruan")
                                        .setMimeType("application/vnd.android.package-archive")
                                        .setAllowedOverMetered(true)
                                        .setAllowedOverRoaming(false)
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalPublicDir(
                                            Environment.DIRECTORY_DOWNLOADS,
                                            "ZORASPORTS-${current.versionName}.apk"
                                        )
                                    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    downloadMessage = ""
                                    downloadProgress = 0
                                    downloadedBytes = 0L
                                    totalBytes = -1L
                                    downloadSpeed = 0L
                                    activeDownloadId = manager.enqueue(request)
                                }.onFailure {
                                    downloadMessage = it.localizedMessage ?: "Unduhan gagal dimulai."
                                    Toast.makeText(context, downloadMessage, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = activeDownloadId == null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D91B9))
                    ) {
                        Text(
                            if (activeDownloadId != null) "Mengunduh…"
                            else "Unduh & Pasang Pembaruan",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    }
                    Text(
                        "Nanti saja",
                        color = muted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(panelInner)
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                            .clickable { shownAt = current.updatedAt }
                    )
                }
            }
        }
    }
}

@Composable
fun UpdateAwareStreamScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val isLight = ZoraThemeColors.isLight
    val pageTop = if (isLight) Color(0xFFF5F8FB) else Color(0xFF0A1A2A)
    val pageBottom = if (isLight) Color(0xFFE6EEF5) else Color(0xFF142D43)
    val cardColor = if (isLight) Color(0xFFFFFFFF) else Color(0xE91B344A)
    val cardBorder = if (isLight) Color(0xFFCBD8E3) else Color(0xFF6BAFD0).copy(alpha = 0.35f)
    val headingColor = if (isLight) Color(0xFF087F9A) else Color(0xFF82D2F5)
    val mainText = if (isLight) Color(0xFF142536) else Color.White
    val secondaryText = if (isLight) Color(0xFF40566A) else Color(0xFFD2E1EC)
    val mutedText = if (isLight) Color(0xFF647789) else Color(0xFFB7C9D8)
    val noteText = if (isLight) Color(0xFF805313) else Color(0xFFFFD18A)
    val actionColor = if (isLight) Color(0xFF087F9A) else Color(0xFF328CC8)
    val installedVersion = remember {
        runCatching {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            )
        }.getOrDefault(0L)
    }
    var announcement by remember { mutableStateOf<PublicAnnouncement?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retryToken by remember { mutableStateOf(0) }

    DisposableEffect(retryToken) {
        val listener = PublicAnnouncementSource.listen(
            onData = {
                announcement = it
                loading = false
                failed = false
            },
            onError = {
                loading = false
                failed = true
            }
        )
        onDispose { PublicAnnouncementSource.remove(listener) }
    }

    val update = announcement
    when {
        loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ZoraThemeColors.accent)
        }
        failed -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    "Tidak dapat memuat informasi streaming. Periksa koneksi internet.",
                    color = ZoraThemeColors.text,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = {
                        failed = false
                        loading = true
                        retryToken++
                    }
                ) {
                    Text("COBA LAGI")
                }
            }
        }
        else -> PublicStreamScreen(modifier = modifier)
    }
}
