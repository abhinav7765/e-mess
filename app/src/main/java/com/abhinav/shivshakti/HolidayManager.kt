package com.abhinav.shivshakti

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar

class HolidayManager(private val firestore: FirebaseFirestore, private val listener: HolidayManagerListener) {

    interface HolidayManagerListener {
        fun onHolidayMarked(message: String)
        fun onHolidayMarkError(message: String)
    }

    suspend fun markAsHoliday(date: Date, locationId: String) {
        withContext(Dispatchers.IO) {
            try {
                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
                val usersSnapshot = firestore.collection("locations").document(locationId).collection("users").get().await()
                val userIds = usersSnapshot.documents.map { it.id }

                val calendar = Calendar.getInstance()
                calendar.add(Calendar.MONTH, 3)
                val expireAt = calendar.time

                for (userId in userIds) {
                    val attendanceRef = firestore.collection("locations").document(locationId)
                        .collection("student_attendance").document(userId)
                    firestore.runTransaction { transaction ->
                        val snapshot = transaction.get(attendanceRef)
                        val newAttendance = mapOf("date" to dateStr, "status" to "Holiday")
                        if (snapshot.exists()) {
                            transaction.update(
                                attendanceRef,
                                "attendance",
                                FieldValue.arrayUnion(newAttendance)
                            )
                        } else {
                            transaction.set(
                                attendanceRef,
                                mapOf("attendance" to listOf(newAttendance), "expireAt" to expireAt)
                            )
                        }
                        null
                    }.await()
                }
                withContext(Dispatchers.Main) {
                    listener.onHolidayMarked("Marked $dateStr as a holiday for all users")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    listener.onHolidayMarkError("Failed to mark holiday: ${e.message}")
                }
            }
        }
    }
}
