package com.abhinav.shivshakti

import com.google.firebase.Firebase
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class NotificationSender(private val listener: NotificationSendListener) {

    interface NotificationSendListener {
        fun onNotificationSent(message: String)
        fun onNotificationFailed(message: String)
    }

    suspend fun sendNotification(title: String, message: String, locationId: String) {
        withContext(Dispatchers.IO) {
            try {
                val topic = "location_$locationId"
                val remoteMessage = RemoteMessage.Builder(topic)
                    .setMessageId("m-" + UUID.randomUUID().toString())
                    .addData("title", title)
                    .addData("message", message)
                    .build()
                Firebase.messaging.send(remoteMessage)
                withContext(Dispatchers.Main) {
                    listener.onNotificationSent("Notification sent successfully")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    listener.onNotificationFailed("Failed to send notification: ${e.message}")
                }
            }
        }
    }
}
