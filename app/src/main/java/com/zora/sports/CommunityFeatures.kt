package com.zora.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.GoogleAuthProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

private const val COMMUNITY_DB =
    "https://zorasports-cf452-default-rtdb.asia-southeast1.firebasedatabase.app/"

private object CommunitySession {
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val database: FirebaseDatabase by lazy { FirebaseDatabase.getInstance(COMMUNITY_DB) }

    fun ensureSignedIn(onReady: (String?, String?) -> Unit) {
        val current = auth.currentUser
        if (current != null) {
            onReady(current.uid, null)
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { onReady(it.user?.uid, null) }
            .addOnFailureListener { onReady(null, it.message ?: "Login komunitas gagal.") }
    }
}

private object CommunityGoogleAuth {
    private const val WEB_CLIENT_ID = "1006039613910-a6jurm431t9goln7a94ul35u937pii64.apps.googleusercontent.com"

    fun signInIntent(activity: Activity): Intent {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(WEB_CLIENT_ID)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(activity, options).signInIntent
    }

    fun finish(data: Intent?, onResult: (com.google.firebase.auth.FirebaseUser?, String?) -> Unit) {
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
            val token = account.idToken
            if (token.isNullOrBlank()) {
                onResult(null, "Token Google tidak tersedia.")
                return
            }
            FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                .addOnSuccessListener { onResult(it.user, null) }
                .addOnFailureListener { onResult(null, it.message ?: "Login Google gagal.") }
        } catch (e: Exception) {
            onResult(null, e.message ?: "Login Google dibatalkan.")
        }
    }
}

private fun safeCommunityName(value: String): String =
    value.trim().replace(Regex("[\\r\\n\\t]"), " ").take(22)

private fun safeCommunityMessage(value: String): String =
    value.trim().replace(Regex("[\\r\\n\\t]+"), " ").take(240)

private fun communityMessageProblem(value: String): String? {
    if (value.isBlank()) return "Pesan tidak boleh kosong."
    if (value.length > 240) return "Pesan maksimal 240 karakter."
    if (Regex("(https?://|www\\.)", RegexOption.IGNORE_CASE).containsMatchIn(value)) {
        return "Tautan tidak diizinkan di ruang chat."
    }
    val blocked = listOf("kontol", "memek", "ngentot", "anjing", "bangsat")
    if (blocked.any { Regex("\\b" + Regex.escape(it) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(value) }) {
        return "Pesan mengandung kata yang tidak diizinkan."
    }
    return null
}

@Composable
fun CommunityPredictionsPage(modifier: Modifier = Modifier, onBack: () -> Unit) {
    var matches by remember { mutableStateOf<List<FixtureItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        loading = true
        error = null
        try {
            matches = FootballRepository.getTodayMatches()
        } catch (e: Exception) {
            error = e.message ?: "Pertandingan belum dapat dimuat."
        } finally {
            loading = false
        }
    }

    Column(modifier.fillMaxSize().background(ZoraThemeColors.background)) {
        CommunityPageHeader("PREDIKSI SKOR", "Pilih skor pertandingan hari ini", onBack)
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ZoraThemeColors.accent)
            }
            error != null -> Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Data pertandingan belum tersedia", color = ZoraThemeColors.text, fontWeight = FontWeight.Bold)
                Text(error.orEmpty(), color = ZoraThemeColors.muted, fontSize = 12.sp)
                OutlinedButton(onClick = { refreshKey++ }) { Text("COBA LAGI") }
            }
            matches.isEmpty() -> Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Belum ada pertandingan hari ini.", color = ZoraThemeColors.muted)
                OutlinedButton(onClick = { refreshKey++ }) { Text("PERBARUI") }
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(matches, key = { it.fixture?.id ?: it.hashCode() }) { match ->
                    PredictionMatchRow(match)
                }
            }
        }
    }
}

@Composable
private fun PredictionMatchRow(match: FixtureItem) {
    val fixtureId = match.fixture?.id ?: return
    val home = match.teams?.home?.name ?: "Home"
    val away = match.teams?.away?.name ?: "Away"
    val status = match.fixture?.status?.short ?: "TBD"
    var uid by remember { mutableStateOf(CommunitySession.auth.currentUser?.uid) }
    var authError by remember { mutableStateOf<String?>(null) }
    var homeScore by remember { mutableStateOf("") }
    var awayScore by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    var voteCount by remember { mutableIntStateOf(0) }
    var voteRows by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    val exactCount = voteRows.count { it.first == homeScore.toIntOrNull() && it.second == awayScore.toIntOrNull() && homeScore.isNotBlank() && awayScore.isNotBlank() }
    val predictionOpen = status == "NS" || status == "TBD"
    var saving by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    val votesRef = remember(fixtureId) {
        CommunitySession.database.reference.child("community/predictions").child(fixtureId.toString())
    }

    LaunchedEffect(Unit) {
        CommunitySession.ensureSignedIn { id, error ->
            uid = id
            authError = error
        }
    }

    DisposableEffect(votesRef, uid) {
        if (uid == null) {
            onDispose { }
        } else {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                voteCount = snapshot.childrenCount.toInt()
                val mine = uid?.let { snapshot.child(it) }
                if (mine?.exists() == true) {
                    homeScore = (mine.child("home").getValue(Int::class.java) ?: 0).toString()
                    awayScore = (mine.child("away").getValue(Int::class.java) ?: 0).toString()
                    submitted = true
                }
                voteRows = snapshot.children.mapNotNull { row ->
                    val h = row.child("home").getValue(Int::class.java)
                    val a = row.child("away").getValue(Int::class.java)
                    if (h != null && a != null) h to a else null
                }
            }
            override fun onCancelled(error: DatabaseError) {
                resultMessage = "Prediksi ditolak Firebase [${error.code}]: ${error.message}"
            }
        }
        votesRef.addValueEventListener(listener)
        onDispose { votesRef.removeEventListener(listener) }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp)
            .border(width = 0.7.dp, color = ZoraThemeColors.border, shape = RoundedCornerShape(13.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(match.league?.name ?: "Pertandingan", color = ZoraThemeColors.muted, fontSize = 10.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(home, color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("VS", color = ZoraThemeColors.muted, fontSize = 9.sp)
            Text(away, color = ZoraThemeColors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            ScoreInput(homeScore) { homeScore = it.filter(Char::isDigit).take(2) }
            Text("  :  ", color = ZoraThemeColors.muted, fontWeight = FontWeight.Bold)
            ScoreInput(awayScore) { awayScore = it.filter(Char::isDigit).take(2) }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = {
                    val h = homeScore.toIntOrNull()
                    val a = awayScore.toIntOrNull()
                    if (h == null || a == null || h > 30 || a > 30) {
                        resultMessage = "Masukkan skor 0–30."
                    } else if (!predictionOpen) {
                        resultMessage = "Prediksi ditutup setelah pertandingan dimulai."
                    } else if (uid == null) {
                        resultMessage = authError ?: "Menyiapkan akun komunitas…"
                    } else {
                        saving = true
                        votesRef.child(uid!!).setValue(
                            mapOf("home" to h, "away" to a, "updatedAt" to ServerValue.TIMESTAMP)
                        ).addOnSuccessListener {
                            submitted = true
                            resultMessage = "Prediksi tersimpan."
                            saving = false
                        }.addOnFailureListener {
                            resultMessage = "Gagal menyimpan. Periksa koneksi atau izin Firebase."
                            saving = false
                        }
                    }
                },
                enabled = !saving && predictionOpen && uid != null,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZoraThemeColors.accent,
                    contentColor = ZoraThemeColors.text,
                    disabledContainerColor = ZoraThemeColors.panelLight,
                    disabledContentColor = ZoraThemeColors.muted
                )
            ) { Text(if (saving) "..." else if (submitted) "UBAH" else "PREDIKSI", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$voteCount prediksi komunitas • $exactCount memilih skor ini", color = ZoraThemeColors.muted, fontSize = 10.sp)
            Text(if (submitted) "Prediksimu tersimpan" else "Belum memilih", color = ZoraThemeColors.accent, fontSize = 10.sp)
        }
        resultMessage?.let { Text(it, color = ZoraThemeColors.muted, fontSize = 10.sp) }
        if (authError != null) Text(authError.orEmpty() + "  •  Periksa Firebase Authentication anonim.", color = MaterialTheme.colorScheme.error, fontSize = 10.sp)
    }
}

@Composable
private fun ScoreInput(value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.width(54.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = androidx.compose.ui.text.TextStyle(
            color = ZoraThemeColors.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ZoraThemeColors.text,
            unfocusedTextColor = ZoraThemeColors.text,
            focusedContainerColor = ZoraThemeColors.panel,
            unfocusedContainerColor = ZoraThemeColors.panel,
            disabledContainerColor = ZoraThemeColors.panel,
            focusedBorderColor = ZoraThemeColors.accent,
            unfocusedBorderColor = ZoraThemeColors.border,
            cursorColor = ZoraThemeColors.accent
        )
    )
}

data class CommunityChatMessage(
    val uid: String = "",
    val name: String = "",
    val text: String = "",
    val createdAt: Long = 0L
)

@Composable
fun CommunityLiveChatPage(modifier: Modifier = Modifier, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("zora_community", android.content.Context.MODE_PRIVATE) }
    var nickname by remember { mutableStateOf(prefs.getString("nickname", "") ?: "") }
    var nameDraft by remember { mutableStateOf(nickname) }
    var googleUser by remember { mutableStateOf(CommunitySession.auth.currentUser?.takeIf { user -> user.providerData.any { it.providerId == "google.com" } }) }
    var uid by remember { mutableStateOf(googleUser?.uid) }
    var googleBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<Pair<String, CommunityChatMessage>>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var lastSentAt by remember { mutableLongStateOf(0L) }
    val messagesRef = remember { CommunitySession.database.reference.child("community/chat/messages") }
    var databaseConnected by remember { mutableStateOf<Boolean?>(null) }
    val chatListState = rememberLazyListState()

    DisposableEffect(Unit) {
        val connectionRef = CommunitySession.database.getReference(".info/connected")
        val connectionListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) { databaseConnected = snapshot.getValue(Boolean::class.java) == true }
            override fun onCancelled(error: DatabaseError) { databaseConnected = false }
        }
        connectionRef.addValueEventListener(connectionListener)
        onDispose { connectionRef.removeEventListener(connectionListener) }
    }

    val activity = context as? Activity
    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        googleBusy = true
        CommunityGoogleAuth.finish(result.data) { user, problem ->
            googleUser = user
            uid = user?.uid
            authError = problem
            if (user != null && nickname.isBlank()) {
                val suggested = safeCommunityName(user.displayName.orEmpty().ifBlank { user.email?.substringBefore("@").orEmpty() })
                nickname = suggested
                nameDraft = suggested
                prefs.edit().putString("nickname", suggested).apply()
            }
            googleBusy = false
        }
    }


    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) chatListState.animateScrollToItem(messages.lastIndex)
    }

    DisposableEffect(messagesRef, uid) {
        if (uid == null) {
            onDispose { }
        } else {
        val query = messagesRef.orderByChild("createdAt").limitToLast(60)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                messages = snapshot.children.mapNotNull { child ->
                    val message = child.getValue(CommunityChatMessage::class.java)
                    if (message != null) child.key?.let { it to message } else null
                }.sortedBy { it.second.createdAt }
            }
            override fun onCancelled(problem: DatabaseError) {
                error = "Chat ditolak Firebase [${problem.code}]: ${problem.message}"
            }
        }
        query.addValueEventListener(listener)
        onDispose { query.removeEventListener(listener) }
        }
    }

    Column(modifier.fillMaxSize().background(ZoraThemeColors.background)) {
        Row(
            Modifier.fillMaxWidth().background(ZoraThemeColors.panel).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = ZoraThemeColors.text)
            }
            Box(
                Modifier.size(38.dp).clip(CircleShape)
                    .background(ZoraThemeColors.accent.copy(alpha = 0.16f))
                    .border(1.dp, ZoraThemeColors.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Send, contentDescription = null, tint = ZoraThemeColors.accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("ZORA GLOBAL CHAT", color = ZoraThemeColors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Grup publik suporter ZORASPORTS", color = ZoraThemeColors.muted, fontSize = 10.sp)
            }
            Box(Modifier.size(7.dp).clip(CircleShape).background(if (databaseConnected == true) Color(0xFF42C98A) else ZoraThemeColors.muted))
            Spacer(Modifier.width(5.dp))
            Text(if (databaseConnected == true) "ONLINE" else "LIVE", color = ZoraThemeColors.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = ZoraThemeColors.border)
        if (googleUser == null) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Login Google diperlukan", color = ZoraThemeColors.text, fontWeight = FontWeight.Bold)
                Text("Masuk dengan akun Google untuk membaca dan mengirim pesan di Live Chat.", color = ZoraThemeColors.muted, fontSize = 12.sp)
                Button(
                    onClick = { if (activity != null && !googleBusy) googleLauncher.launch(CommunityGoogleAuth.signInIntent(activity)) },
                    enabled = activity != null && !googleBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ZoraThemeColors.accent, contentColor = ZoraThemeColors.background)
                ) { Text(if (googleBusy) "MENGHUBUNGKAN…" else "LANJUTKAN DENGAN GOOGLE") }
                authError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
            }
        } else if (nickname.isBlank()) { {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat nama tampilan", color = ZoraThemeColors.text, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = nameDraft, onValueChange = { nameDraft = safeCommunityName(it) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Contoh: Suporter Garuda") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZoraThemeColors.accent,
                        unfocusedBorderColor = ZoraThemeColors.border
                    )
                )
                Button(
                    onClick = {
                        val clean = safeCommunityName(nameDraft)
                        if (clean.length >= 3) {
                            nickname = clean
                            prefs.edit().putString("nickname", clean).apply()
                        } else error = "Nama minimal 3 karakter."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ZoraThemeColors.accent, contentColor = ZoraThemeColors.background)
                ) { Text("MASUK CHAT") }
                Text("Gunakan nama samaran. Jangan tulis nomor telepon, alamat, atau data pribadi.", color = ZoraThemeColors.muted, fontSize = 10.sp)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Masuk sebagai $nickname", color = ZoraThemeColors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(when (databaseConnected) { true -> "TERHUBUNG"; false -> "KONEKSI TERPUTUS"; null -> "MENGHUBUNGKAN…" }, color = if (databaseConnected == true) ZoraThemeColors.accent else ZoraThemeColors.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("Semua pengguna ZORASPORTS dapat membaca dan mengirim pesan di grup ini.", color = ZoraThemeColors.muted, fontSize = 9.sp)
                }
                TextButton(onClick = {
                    nickname = ""
                    nameDraft = ""
                    prefs.edit().remove("nickname").apply()
                }) { Text("GANTI", color = ZoraThemeColors.accent, fontSize = 10.sp) }
            }
            HorizontalDivider(color = ZoraThemeColors.border)
            if (messages.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(if (databaseConnected == false) "Koneksi chat terputus" else "Belum ada obrolan", color = ZoraThemeColors.text, fontWeight = FontWeight.SemiBold)
                        Text(if (databaseConnected == false) "Periksa internet lalu coba lagi." else "Mulai percakapan dengan suporter lain.", color = ZoraThemeColors.muted, fontSize = 11.sp)
                    }
                }
            } else {
            LazyColumn(
                state = chatListState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(messages, key = { it.first }) { (key, message) ->
                    ChatMessageRow(
                        key, message, isMine = message.uid == uid,
                        onReport = {
                            val userId = uid
                            if (userId != null) {
                                CommunitySession.database.reference
                                    .child("community/chat/reports").child(key).child(userId)
                                    .setValue(mapOf("reason" to "Pesan tidak pantas", "createdAt" to ServerValue.TIMESTAMP))
                                    .addOnFailureListener { error = "Laporan gagal dikirim." }
                                    .addOnSuccessListener { error = "Laporan dikirim ke moderator." }
                            }
                        }
                    )
                }
            }
            }
            Row(
                Modifier.fillMaxWidth().background(ZoraThemeColors.panel.copy(alpha = 0.96f)).padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it.take(260) },
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp)), placeholder = { Text("Pesan ke grup…", fontSize = 12.sp) },
                    maxLines = 3, shape = RoundedCornerShape(24.dp), colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZoraThemeColors.accent,
                        unfocusedBorderColor = ZoraThemeColors.border
                    )
                )
                IconButton(
                    enabled = !sending && uid != null && draft.isNotBlank(),
                    onClick = {
                        val clean = safeCommunityMessage(draft)
                        val problem = communityMessageProblem(clean)
                        val now = System.currentTimeMillis()
                        when {
                            problem != null -> error = problem
                            now - lastSentAt < 3500L -> error = "Tunggu sebentar sebelum mengirim pesan lagi."
                            uid == null -> error = authError ?: "Menghubungkan akun komunitas…"
                            else -> {
                                sending = true
                                messagesRef.push().setValue(
                                    CommunityChatMessage(uid!!, nickname, clean, now)
                                ).addOnSuccessListener {
                                    draft = ""
                                    lastSentAt = now
                                    error = null
                                    sending = false
                                }.addOnFailureListener {
                                    error = "Firebase menolak pesan: ${it.message ?: "Periksa aturan akses Firebase."}"
                                    sending = false
                                }
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Kirim pesan", tint = ZoraThemeColors.accent)
                }
            }
        }
        error?.let { Text(it, color = ZoraThemeColors.muted, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
        authError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun ChatMessageRow(
    key: String,
    message: CommunityChatMessage,
    isMine: Boolean,
    onReport: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(13.dp))
                 .background(
                    if (isMine) Color(0xFF164A62).copy(alpha = if (ZoraThemeColors.isLight) 0.16f else 0.92f)
                    else ZoraThemeColors.panel
                )
                .border(0.7.dp, if (isMine) ZoraThemeColors.accent.copy(alpha = 0.28f) else ZoraThemeColors.border.copy(alpha = 0.55f), RoundedCornerShape(15.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isMine) "Kamu" else message.name.take(22), color = if (isMine) ZoraThemeColors.accent else Color(0xFF63B9D7), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (!isMine) IconButton(onClick = onReport, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.Flag, contentDescription = "Laporkan pesan", tint = ZoraThemeColors.muted, modifier = Modifier.size(13.dp))
                }
            }
            Text(message.text.take(240), color = ZoraThemeColors.text, fontSize = 12.sp, lineHeight = 17.sp)
            Text(
                java.text.SimpleDateFormat("HH:mm", java.util.Locale("id", "ID")).format(java.util.Date(message.createdAt)),
                color = ZoraThemeColors.muted, fontSize = 8.sp,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun CommunityPageHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(ZoraThemeColors.background).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Kembali", tint = ZoraThemeColors.text)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = ZoraThemeColors.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
            Text(subtitle, color = ZoraThemeColors.muted, fontSize = 10.sp)
        }
    }
    HorizontalDivider(color = ZoraThemeColors.border)
}
