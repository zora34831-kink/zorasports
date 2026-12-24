package com.zora.sports

import android.text.Html
import android.util.Xml
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL

private data class FootballNewsItem(
    val title: String,
    val link: String,
    val summary: String,
    val publishedAt: String,
    val imageUrl: String?,
    val source: String
)

private object FootballNewsRepository {
    private val feeds = listOf(
        "https://news.google.com/rss/search?q=sepak+bola+OR+Liga+1+OR+transfer+pemain&hl=id&gl=ID&ceid=ID:id",
        "https://feeds.bbci.co.uk/sport/football/rss.xml",
        "https://www.skysports.com/rss/11095"
    )

    suspend fun load(): List<FootballNewsItem> = withContext(Dispatchers.IO) {
        val collected = linkedMapOf<String, FootballNewsItem>()
        val errors = mutableListOf<String>()

        feeds.forEach { feedUrl ->
            try {
                val connection = URL(feedUrl).openConnection() as HttpURLConnection
                try {
                    connection.instanceFollowRedirects = true
                    connection.requestMethod = "GET"
                    connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android 16; ZORASPORTS/1.8)")
                    connection.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                    connection.connectTimeout = 9000
                    connection.readTimeout = 12000

                    val code = connection.responseCode
                    if (code !in 200..299) throw IllegalStateException("HTTP $code")

                    val parser = Xml.newPullParser()
                    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                    connection.inputStream.buffered().use { parser.setInput(it, "UTF-8") }
                    var event = parser.eventType

                    while (event != XmlPullParser.END_DOCUMENT && collected.size < 60) {
                        if (event == XmlPullParser.START_TAG &&
                            parser.name.substringAfter(':').equals("item", true)
                        ) {
                            var title = ""
                            var link = ""
                            var description = ""
                            var date = ""
                            var image: String? = null
                            var source = ""
                            var inside = true

                            while (inside) {
                                event = parser.next()
                                if (event == XmlPullParser.START_TAG) {
                                    val tag = parser.name.substringAfter(':').lowercase()
                                    when (tag) {
                                        "title" -> title = parser.nextText().trim()
                                        "link" -> link = parser.nextText().trim()
                                        "description", "summary" -> description = parser.nextText().trim()
                                        "pubdate", "published", "updated" -> date = parser.nextText().trim()
                                        "source" -> source = parser.nextText().trim()
                                        "enclosure", "thumbnail", "content" -> {
                                            image = parser.getAttributeValue(null, "url")
                                                ?: parser.getAttributeValue("http://search.yahoo.com/mrss/", "url")
                                                ?: image
                                        }
                                    }
                                } else if (event == XmlPullParser.END_TAG &&
                                    parser.name.substringAfter(':').equals("item", true)
                                ) {
                                    inside = false
                                } else if (event == XmlPullParser.END_DOCUMENT) {
                                    inside = false
                                }
                            }

                            val cleanTitle = Html.fromHtml(title, Html.FROM_HTML_MODE_COMPACT)
                                .toString().replace(Regex("\\s+"), " ").trim()
                            if (cleanTitle.isNotBlank() && link.startsWith("http")) {
                                val cleanSummary = Html.fromHtml(description, Html.FROM_HTML_MODE_COMPACT)
                                    .toString().replace(Regex("\\s+"), " ").trim()
                                val host = runCatching { URL(link).host.removePrefix("www.") }.getOrDefault("Sumber berita")
                                val item = FootballNewsItem(
                                    title = cleanTitle,
                                    link = link,
                                    summary = cleanSummary,
                                    publishedAt = date,
                                    imageUrl = image,
                                    source = source.ifBlank { host.uppercase() }
                                )
                                collected.putIfAbsent(link, item)
                            }
                        } else {
                            event = parser.next()
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                errors += e.message ?: "Feed gagal"
            }
        }

        if (collected.isEmpty()) {
            throw IllegalStateException(
                if (errors.isEmpty()) "Belum ada berita sepak bola yang tersedia."
                else "Sumber berita tidak dapat dimuat. Periksa koneksi lalu coba lagi."
            )
        }
        collected.values.toList().sortedByDescending { it.publishedAt }.take(50)
    }
}
@Composable
fun FootballNewsPage(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    var news by remember { mutableStateOf<List<FootballNewsItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf("SEMUA") }
    var searchText by remember { mutableStateOf("") }
    val categories = listOf("SEMUA", "BERITA", "TRANSFER", "KLUB")

    LaunchedEffect(refresh) {
        loading = true
        error = null
        try {
            news = withTimeout(22000L) { FootballNewsRepository.load() }
            if (news.isEmpty()) error = "Belum ada berita yang tersedia."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Gagal memuat berita sepak bola."
        } finally {
            loading = false
        }
    }

    Column(modifier = modifier.fillMaxSize().background(ZoraThemeColors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("ZORA SPORTS / NEWSROOM", color = ZoraThemeColors.accent,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text("Football News", color = ZoraThemeColors.text,
                    fontSize = 23.sp, fontWeight = FontWeight.Black)
                Text("Berita sepak bola terbaru • BBC Sport", color = ZoraThemeColors.muted, fontSize = 11.sp)
            }
            IconButton(onClick = { refresh++ }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "Muat ulang berita",
                    tint = ZoraThemeColors.accent)
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            categories.forEach { item ->
                val active = category == item
                Surface(onClick = { category = item }, shape = RoundedCornerShape(20.dp),
                    color = if (active) ZoraThemeColors.accent.copy(alpha = 0.18f) else ZoraThemeColors.panel,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (active) ZoraThemeColors.accent.copy(alpha = 0.55f) else ZoraThemeColors.border)) {
                    Text(item, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (active) ZoraThemeColors.accent else ZoraThemeColors.muted,
                        fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedTextField(
            value = searchText, onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true, placeholder = { Text("Cari berita, klub, atau pemain…", fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = ZoraThemeColors.muted) },
            trailingIcon = { if (searchText.isNotEmpty()) IconButton(onClick = { searchText = "" }) { Icon(Icons.Default.Close, "Hapus", tint = ZoraThemeColors.muted) } },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ZoraThemeColors.accent, unfocusedBorderColor = ZoraThemeColors.border)
        )
        val visibleNews = news.filter { article ->
            val text = (article.title + " " + article.summary).lowercase()
            val matchesSearch = searchText.isBlank() || text.contains(searchText.trim().lowercase())
            val matchesCategory = when (category) {
                "TRANSFER" -> listOf("transfer", "sign", "loan", "deal", "bid", "rumour", "rumor", "joins", "contract").any { text.contains(it) }
                "KLUB" -> listOf("club", "manager", "coach", "league", "champions", "premier", "arsenal", "chelsea", "liverpool", "barcelona", "madrid").any { text.contains(it) }
                "BERITA" -> true
                else -> true
            }
            matchesSearch && matchesCategory
        }
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = ZoraThemeColors.accent)
                    Text("Mengambil berita terbaru...", color = ZoraThemeColors.muted, fontSize = 12.sp)
                }
            }
            error != null -> Box(Modifier.weight(1f).fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Newspaper, null, tint = ZoraThemeColors.muted,
                        modifier = Modifier.size(35.dp))
                    Text(error.orEmpty(), color = ZoraThemeColors.text, fontSize = 13.sp)
                    TextButton(onClick = { refresh++ }) {
                        Text("COBA LAGI", color = ZoraThemeColors.accent)
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                item {
                    Text(visibleNews.size.toString() + " ARTIKEL DITEMUKAN",
                        color = ZoraThemeColors.muted, fontSize = 9.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
                items(visibleNews, key = { it.link }) { item ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { runCatching { uriHandler.openUri(item.link) } },
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                            if (!item.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.imageUrl,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxWidth().height(178.dp),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(item.source + "  •  FOOTBALL", color = ZoraThemeColors.accent,
                                    fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(item.title, color = ZoraThemeColors.text,
                                    fontSize = 15.sp, lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 3,
                                    overflow = TextOverflow.Ellipsis)
                                if (item.summary.isNotBlank()) {
                                    Text(item.summary, color = ZoraThemeColors.muted,
                                        fontSize = 11.sp, lineHeight = 16.sp,
                                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.publishedAt, color = ZoraThemeColors.muted,
                                        fontSize = 9.sp, maxLines = 1, modifier = Modifier.weight(1f),
                                        overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("BACA BERITA", color = ZoraThemeColors.accent,
                                            fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(5.dp))
                                        Icon(Icons.Default.OpenInNew, null, tint = ZoraThemeColors.accent,
                                            modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                    HorizontalDivider(color = ZoraThemeColors.border)
                    }
                }
                if (visibleNews.isEmpty()) item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("Tidak ada berita yang cocok dengan pencarian ini.", color = ZoraThemeColors.muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
