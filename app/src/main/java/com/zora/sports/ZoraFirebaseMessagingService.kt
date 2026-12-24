package com.zora.sports

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ZoraFirebaseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val versionCode = data["versionCode"]?.toLongOrNull() ?: 0L
        val versionName = data["versionName"]
            ?: message.notification?.title?.substringAfterLast(" ")?.takeIf { it.isNotBlank() }
            ?: "terbaru"

        if (versionCode > 0L) {
            UpdateNotificationHelper.showIfNew(
                context = applicationContext,
                versionCode = versionCode,
                versionName = versionName
            )
        }
    }
}
