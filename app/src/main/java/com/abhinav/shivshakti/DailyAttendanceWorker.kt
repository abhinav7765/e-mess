package com.abhinav.shivshakti

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.abhinav.shivshakti.utils.ImageKitUtils
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Suppress("UNCHECKED_CAST")
class DailyAttendanceWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

        private val messLocationMap = mapOf(
            "Government Engineering College, Madhubani" to "GEC_MADHUBANI"
        )
    }

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    override suspend fun doWork(): Result = try {
        val now = Date()
        val todayStr = dateFormatter.format(now)
        val timeStr = timeFormatter.format(now)

        for (locationId in messLocationMap.values) {
            processLocation(locationId, todayStr, timeStr)
        }

        ImageKitUtils.deleteOldFiles()

        scheduleNextWorker()
        Result.success()
    } catch (e: Exception) {
        Log.e("DailyAttendanceWorker", "Error processing attendance", e)
        Result.retry()
    }

    private suspend fun processLocation(locationId: String, todayStr: String, timeStr: String) {
        val locationRef = firestore.collection("locations").document(locationId)

        val usersSnapshot = locationRef.collection("users")
            .whereEqualTo("role", "User")
            .get()
            .await()

        val leaveRequestsSnapshot = locationRef.collection("leave_requests")
            .whereIn("status", listOf("approved", "pending"))
            .get()
            .await()

        val subscribedUsersSnapshot = locationRef.collection("subscribed_users").get().await()
        val subscribedUserIds = subscribedUsersSnapshot.documents.map { it.id }.toSet()

        val leaveMap = extractLeaveStudents(leaveRequestsSnapshot, todayStr)

        for (userDoc in usersSnapshot.documents) {
            val userId = userDoc.id
            updateAttendanceForStudent(
                userId,
                locationId,
                todayStr,
                timeStr,
                leaveMap.contains(userId),
                subscribedUserIds.contains(userId)
            )
        }
    }

    private fun extractLeaveStudents(leaveRequests: QuerySnapshot, todayStr: String): Set<String> {
        val today = dateFormatter.parse(todayStr) ?: return emptySet()
        return leaveRequests.documents.mapNotNull { doc ->
            try {
                val startStr = doc.getString("start_date")
                val endStr = doc.getString("end_date")
                val studentId = doc.getString("student_id")

                if (startStr != null && endStr != null && studentId != null) {
                    val startDate = dateFormatter.parse(startStr)
                    val endDate = dateFormatter.parse(endStr)
                    if (startDate != null && endDate != null) {
                        if (!today.before(startDate) && !today.after(endDate)) {
                            studentId
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                } else {
                    null
                }
            } catch (e: java.text.ParseException) {
                Log.e(
                    "DailyAttendanceWorker",
                    "Could not parse date from leave request for doc ${doc.id}",
                    e
                )
                null
            }
        }.toSet()
    }

    private suspend fun updateAttendanceForStudent(
        userId: String,
        locationId: String,
        todayStr: String,
        timeStr: String,
        isOnLeave: Boolean,
        isSubscribed: Boolean
    ) {
        val studentRef = firestore.collection("locations")
            .document(locationId).collection("student_attendance").document(userId)
        val dailyRef = firestore.collection("locations")
            .document(locationId)
            .collection("attendance_daily")
            .document(todayStr)

        val calendar = Calendar.getInstance()
        calendar.add(Calendar.MONTH, 3)
        val expireAt = calendar.time

        firestore.runTransaction { transaction ->
            val studentDoc = transaction.get(studentRef)
            val dailyDoc = transaction.get(dailyRef)

            val attendanceList = (studentDoc.get("attendance") as? List<Map<String, Any>>)
                ?.toMutableList() ?: mutableListOf()

            val todaysAttendance = attendanceList.find { it["date"] == todayStr }

            val status: String
            val time: String

            if (todaysAttendance != null) {
                status = todaysAttendance["status"] as? String ?: "absent"
                time = todaysAttendance["time"] as? String ?: timeStr
            } else {
                status = if (isOnLeave) "leave" else if (isSubscribed) "present" else "absent"
                time = timeStr
                attendanceList.add(mapOf("date" to todayStr, "status" to status, "time" to time))
                transaction.set(
                    studentRef,
                    mapOf("attendance" to attendanceList, "expireAt" to expireAt),
                    SetOptions.merge()
                )
            }

            fun updateDailyAttendanceList(listName: String, countName: String) {
                val studentList =
                    (dailyDoc.get(listName) as? List<Map<String, Any>>)?.toMutableList()
                        ?: mutableListOf()
                if (studentList.none { it["student_id"] == userId }) {
                    studentList.add(mapOf("student_id" to userId, "time" to time))
                    transaction.set(
                        dailyRef,
                        mapOf(
                            "date" to todayStr,
                            listName to studentList,
                            countName to studentList.size,
                            "expireAt" to expireAt
                        ),
                        SetOptions.merge()
                    )
                }
            }

            when (status) {
                "present" -> updateDailyAttendanceList("present_students", "present_count")
                "leave" -> updateDailyAttendanceList("leave_students", "leave_count")
                "absent" -> updateDailyAttendanceList("absent_students", "absent_count")
                "holiday" -> updateDailyAttendanceList("holiday_students", "holiday_count")
            }
        }
    }

    private fun scheduleNextWorker() {
        val workManager = WorkManager.getInstance(appContext)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val calendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val delay = calendar.timeInMillis - System.currentTimeMillis()

        val request = OneTimeWorkRequestBuilder<DailyAttendanceWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniqueWork(
            "DailyAttendanceWorker",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
