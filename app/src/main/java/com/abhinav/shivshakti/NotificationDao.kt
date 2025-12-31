package com.abhinav.shivshakti

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Insert
    suspend fun insert(notification: Notification)

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<Notification>>

    @Query("DELETE FROM notifications WHERE timestamp < :threeDaysAgo")
    suspend fun deleteNotificationsOlderThan(threeDaysAgo: Long)

    @Query("SELECT COUNT(*) FROM notifications")
    fun getNotificationCount(): Flow<Int>
}
