package com.zora.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

private data class AdminAnnouncement(
    var information: String = "",
    var whatsNewTitle: String = "Apa yang baru?",
    var description: String = "",
    var versionName: String = "",
    var link: String = "",
    var updatedAt: Long = 0L,
    var published: Boolean = false,
    var popupEnabled: Boolean = true
)

private object AnnouncementAdminRepository {
    private val ref = FirebaseDatabase.getInstance(
        "https://zorasports-cf452-default-rtdb.asia-southeast1.firebasedatabase.app/"
    ).getReference("announcement")

    fun listen(onValue: (AdminAnnouncement?) -> Unit, onError: (String) -> Unit): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onValue(snapshot.getValue(AdminAnnouncement::class.java))
            }
            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        ref.addValueEventListener(listener)
        return listener
    }

    fun removeListener(listener: ValueEventListener) {
        ref.removeEventListener(listener)
    }

    fun setPopupEnabled(enabled: Boolean, done: (Boolean, String) -> Unit) {
        ref.child("popupEnabled").setValue(enabled)
            .addOnSuccessListener {
                done(true, if (enabled) "Popup diaktifkan." else "Popup dinonaktifkan.")
            }
            .addOnFailureListener {
                done(false, it.localizedMessage ?: "Gagal mengubah status popup.")
            }
    }

    fun publish(info: String, whatsNewTitle: String, description: String, versionName: String, done: (Boolean, String) -> Unit) {
        val data = mapOf<String, Any>(
            "information" to info.trim(),
            "whatsNewTitle" to whatsNewTitle.trim(),
            "description" to description.trim(),
            "versionName" to versionName.trim(),
            "updatedAt" to System.currentTimeMillis(),
            "published" to true,
            "popupEnabled" to true
        )
        ref.updateChildren(data)
            .addOnSuccessListener { done(true, "Informasi berhasil dikirim ke seluruh pengguna ZORASPORTS.") }
            .addOnFailureListener { done(false, it.localizedMessage ?: "Gagal mengirim informasi.") }
    }
}

@Composable
fun AnnouncementManager() {
    var information by remember { mutableStateOf("") }
    var whatsNewTitle by remember { mutableStateOf("Apa yang baru?") }
    var description by remember { mutableStateOf("") }
    var versionName by remember { mutableStateOf("1.9.3") }
    var loaded by remember { mutableStateOf(false) }
    var popupEnabled by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var popupBusy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = AnnouncementAdminRepository.listen(
            onValue = { data ->
                if (!loaded && data != null) {
                    information = data.information
                    whatsNewTitle = data.whatsNewTitle.ifBlank { "Apa yang baru?" }
                    description = data.description
                    versionName = data.versionName.ifBlank { "1.9.3" }
                }
                popupEnabled = data?.popupEnabled ?: true
                loaded = true
            },
            onError = {
                message = "Firebase: $it"
                isError = true
            }
        )
        onDispose { AnnouncementAdminRepository.removeListener(listener) }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("INFORMASI POPUP", style = MaterialTheme.typography.titleMedium)
            Text(
                if (popupEnabled) "Popup aktif untuk pengguna ZORASPORTS."
                else "Popup nonaktif dan tidak ditampilkan kepada pengguna.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        popupBusy = true
                        AnnouncementAdminRepository.setPopupEnabled(true) { success, result ->
                            popupBusy = false
                            message = result
                            isError = !success
                        }
                    },
                    enabled = !popupBusy && !popupEnabled,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("AKTIFKAN") }

                OutlinedButton(
                    onClick = {
                        popupBusy = true
                        AnnouncementAdminRepository.setPopupEnabled(false) { success, result ->
                            popupBusy = false
                            message = result
                            isError = !success
                        }
                    },
                    enabled = !popupBusy && popupEnabled,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("NONAKTIFKAN") }
            }

            OutlinedTextField(
                value = information,
                onValueChange = { information = it },
                label = { Text("INFORMASI") },
                placeholder = { Text("Tulis judul informasi") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            OutlinedTextField(
                value = whatsNewTitle,
                onValueChange = { whatsNewTitle = it },
                label = { Text("JUDUL APA YANG BARU?") },
                placeholder = { Text("Apa yang baru?") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = versionName,
                onValueChange = { versionName = it },
                label = { Text("VERSI PEMBARUAN") },
                placeholder = { Text("1.9.3") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("KETERANGAN") },
                placeholder = { Text("Tulis keterangan atau daftar perubahan") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4
            )

            Button(
                onClick = {
                    if (information.isBlank()) {
                        message = "Isi informasi terlebih dahulu."
                        isError = true
                    } else {
                        busy = true
                        message = "Mengirim informasi..."
                        isError = false
                        AnnouncementAdminRepository.publish(information, whatsNewTitle, description, versionName) { success, result ->
                            busy = false
                            message = result
                            isError = !success
                        }
                    }
                },
                enabled = !busy && !popupBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("KIRIM KE SEMUA PENGGUNA")
            }

            if (message.isNotBlank()) {
                Text(
                    message,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
