package com.abhinav.shivshakti

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BalanceCalculator(private val firestore: FirebaseFirestore, private val listener: CalculationListener) {

    interface CalculationListener {
        fun onProgress(message: String)
        fun onComplete(message: String)
        fun onError(message: String)
    }

    suspend fun calculate(locationId: String) {
        withContext(Dispatchers.IO) {
            try {
                val calendar = Calendar.getInstance()
                calendar.add(Calendar.MONTH, -1)
                val monthToProcess = SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.time)

                val calculationDocRef = firestore.collection("locations").document(locationId)
                    .collection("monthly_calculations").document(monthToProcess)

                val calculationDoc = calculationDocRef.get().await()
                if (calculationDoc.exists()) {
                    withContext(Dispatchers.Main) {
                        listener.onError("Balances for $monthToProcess have already been calculated.")
                    }
                    return@withContext
                }

                val usersSnapshot = firestore.collection("locations").document(locationId)
                    .collection("users").get().await()
                val subscribedUsersSnapshot = firestore.collection("locations").document(locationId)
                    .collection("subscribed_users").get().await()
                val subscribedUserIds = subscribedUsersSnapshot.documents.map { it.id }.toSet()

                val subscribedUsers = usersSnapshot.documents.filter { subscribedUserIds.contains(it.id) }
                val totalUsers = subscribedUsers.size

                subscribedUsers.forEachIndexed { index, userDoc ->
                    val userId = userDoc.id
                    val prevBalance = userDoc.getDouble("balance")?.toInt() ?: 0
                    val userName = userDoc.getString("name") ?: "Unknown"

                    withContext(Dispatchers.Main) {
                        listener.onProgress("Processing user ${index + 1} of $totalUsers ($userName)")
                    }

                    val attendanceDoc = firestore.collection("locations").document(locationId)
                        .collection("student_attendance").document(userId).get().await()

                    var totalLeaves = 0
                    var holidays = 0
                    var absentDays = 0

                    if (attendanceDoc.exists()) {
                        val attendanceHistory = attendanceDoc.get("attendance") as? List<Map<String, Any>>
                        attendanceHistory?.forEach {
                            val date = it["date"] as? String ?: ""
                            if (date.startsWith(monthToProcess)) {
                                when (it["status"] as? String) {
                                    "leave" -> totalLeaves++
                                    "holiday" -> holidays++
                                    "absent" -> absentDays++
                                }
                            }
                        }
                    }

                    val newBalance = calculateMonthlyBalance(prevBalance, totalLeaves, holidays, absentDays)

                    val userRef = firestore.collection("locations").document(locationId)
                        .collection("users").document(userId)
                    val paymentRef = userRef.collection("payments").document()

                    val transaction = hashMapOf(
                        "amount" to (newBalance - prevBalance),
                        "date" to monthToProcess,
                        "paymentMethod" to "Monthly Calculation",
                        "timestamp" to FieldValue.serverTimestamp()
                    )

                    firestore.runTransaction {
                        it.update(userRef, "balance", newBalance)
                        it.set(paymentRef, transaction)
                        null
                    }.await()

                    val log = hashMapOf(
                        "userId" to userId,
                        "userName" to userName,
                        "previous_balance" to prevBalance,
                        "leaves" to totalLeaves,
                        "holidays" to holidays,
                        "absent_days" to absentDays,
                        "new_balance" to newBalance,
                        "month" to monthToProcess,
                        "timestamp" to FieldValue.serverTimestamp()
                    )

                    firestore.collection("locations").document(locationId)
                        .collection("logs").add(log).await()
                }

                calculationDocRef.set(mapOf("calculated_at" to FieldValue.serverTimestamp())).await()
                withContext(Dispatchers.Main) {
                    listener.onComplete("Balances for $monthToProcess calculated successfully")
                }
            } catch (e: Exception) {
                Log.e("BalanceCalculator", "Failed to calculate balances", e)
                withContext(Dispatchers.Main) {
                    listener.onError("Failed to calculate balances: ${e.message}")
                }
            }
        }
    }

    private fun calculateMonthlyBalance(
        prevBalance: Int,
        totalLeaves: Int,
        holidays: Int,
        absentDays: Int,
        monthlyBase: Int = 3000,
        perDayCost: Int = 100
    ): Int {
        val extraLeavesRefund = Math.max(totalLeaves - 3, 0) * perDayCost
        val holidayRefund = holidays * perDayCost
        val absentRefund = absentDays * perDayCost

        return prevBalance - monthlyBase + holidayRefund + extraLeavesRefund + absentRefund
    }
}
