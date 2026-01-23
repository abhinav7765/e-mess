package com.abhinav.shivshakti

import android.app.AlertDialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.databinding.DashboardBinding
import com.abhinav.shivshakti.databinding.DialogFeedbackBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.abhinav.shivshakti.R

class Dashboard : Fragment() {

    private var _binding: DashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var foodMenuAdapter: FoodMenuAdapter
    private var balanceListener: ListenerRegistration? = null
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())

        setupRecyclerView()
        fetchUserData()
        fetchTodaysAttendance()
        fetchMeals()
        listenForSubscriptionUpdates()
        subscribeToLocationTopic()
        setupNotificationBadge()

        binding.feedbackCard.setOnClickListener {
            showFeedbackDialog()
        }

        binding.ivNotification.setOnClickListener {
            Log.e("Dashboard", "Notification button clicked.")
            findNavController().navigate(R.id.action_Dashboard_to_notificationsFragment)
        }
    }

    private fun setupNotificationBadge() {
        lifecycleScope.launch {
            val dao = AppDatabase.getDatabase(requireContext()).notificationDao()
            dao.getNotificationCount().collect {
                if (it > 0) {
                    binding.notificationCountBadge.visibility = View.VISIBLE
                    binding.notificationCountBadge.text = it.toString()
                } else {
                    binding.notificationCountBadge.visibility = View.GONE
                }
            }
        }
    }

    private fun subscribeToLocationTopic() {
        val locationId = sessionManager.getLocationId()
        if (locationId != null) {
            FirebaseMessaging.getInstance().subscribeToTopic("location_$locationId")
                .addOnCompleteListener { task ->
                    val msg = if (task.isSuccessful) {
                        "Subscribed to topic: location_$locationId"
                    } else {
                        "Subscription to topic failed"
                    }
                    Log.d("FCM_TOPIC", msg)
                }
        }
    }

    private fun setupRecyclerView() {
        foodMenuAdapter = FoodMenuAdapter()
        binding.foodView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = foodMenuAdapter
        }
    }

    private fun listenForSubscriptionUpdates() {
        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Log.e("Dashboard", "Location ID not found in session.")
            return
        }
        balanceListener = firestore.collection("locations").document(locationId).collection("subscribed_users")
            .document(userId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    return@addSnapshotListener
                }
                updateSubscriptionStatus(snapshot != null && snapshot.exists())
            }
    }

    private fun fetchUserData() {
        val currentUser = auth.currentUser ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Log.e("Dashboard", "Location ID not found in session for user data.")
            return
        }
        firestore.collection("locations").document(locationId).collection("users")
            .document(currentUser.uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    populateMessCard(document)
                    val balance = document.getDouble("balance") ?: 0.0
                    val daysRemaining = if (balance > 0) (balance / 100).toInt() else 0
                    binding.daysRemainingTextView.text = "$daysRemaining days left"
                }
            }
    }

    @Suppress("UNCHECKED_CAST")
    private fun fetchTodaysAttendance() {
        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId() ?: return
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        firestore.collection("locations").document(locationId)
            .collection("student_attendance").document(userId).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val attendanceList = document.get("attendance") as? List<Map<String, Any>>
                    val todaysAttendance = attendanceList?.find { it["date"] == todayStr }
                    if (todaysAttendance != null) {
                        val status = todaysAttendance["status"] as? String ?: "unmarked"
                        updateAttendanceBadge(status)
                    } else {
                        updateAttendanceBadge("unmarked")
                    }
                } else {
                    updateAttendanceBadge("unmarked")
                }
            }
            .addOnFailureListener {
                updateAttendanceBadge("unmarked")
            }
    }

    private fun updateAttendanceBadge(status: String) {
        binding.attendanceStatusTextView.text =
            status.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val badgeDrawable = when (status.lowercase()) {
            "present" -> R.drawable.badge_present
            "absent" -> R.drawable.badge_absent
            "leave" -> R.drawable.badge_leave
            "holiday" -> R.drawable.badge_holiday
            "unmarked" -> R.drawable.badge_unmarked
            else -> 0
        }
        if (badgeDrawable != 0) {
            binding.attendanceStatusTextView.background =
                ContextCompat.getDrawable(requireContext(), badgeDrawable)
            binding.attendanceStatusTextView.visibility = View.VISIBLE
        } else {
            // Fallback to a default unmarked status to prevent layout shifts
            binding.attendanceStatusTextView.text = "Unmarked"
            binding.attendanceStatusTextView.background =
                ContextCompat.getDrawable(requireContext(), R.drawable.badge_unmarked)
            binding.attendanceStatusTextView.visibility = View.VISIBLE
        }
    }

    private fun updateSubscriptionStatus(isSubscribed: Boolean) {
        if (isSubscribed) {
            binding.subscriptionStatusTextView.text = "Subscribed"
            binding.subscriptionStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), R.color.colorSubscribed))
        } else {
            binding.subscriptionStatusTextView.text = "Unsubscribed"
            binding.subscriptionStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), R.color.colorUnsubscribed))
        }
    }

    private fun fetchMeals() {
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Toast.makeText(
                requireContext(),
                "Failed to fetch meals: Location not found",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        lifecycleScope.launch {
            try {
                val querySnapshot =
                    firestore.collection("locations").document(locationId).collection("food_pics")
                        .get().await()
                val foodItems = querySnapshot.toObjects(FoodItem::class.java)
                val displayableItems = mutableListOf<DisplayableItem>()
                var lastDate = ""
                foodItems.forEach { item ->
                    if (item.date != lastDate) {
                        displayableItems.add(DisplayableItem.Header(item.date))
                        lastDate = item.date
                    }
                    displayableItems.add(DisplayableItem.Meal(item))
                }
                foodMenuAdapter.submitList(displayableItems)
            } catch (e: Exception) {
                Toast.makeText(
                    requireContext(),
                    "Failed to fetch meals: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun populateMessCard(userDoc: DocumentSnapshot) {
        binding.nameTextView.text = userDoc.getString("name") ?: "N/A"
        binding.batchTextView.text = "${userDoc.getString("batch") ?: "N/A"} Batch"
        val isHosteller = userDoc.getBoolean("isHosteller") ?: false
        binding.roomTextView.text =
            if (isHosteller) "Room: ${userDoc.getLong("roomNo") ?: "N/A"}" else "Non-Hosteller"
        binding.messLocationTextView.text = userDoc.getString("messLocation") ?: "N/A"
    }

    private fun showFeedbackDialog() {
        val dialogBinding = DialogFeedbackBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .create()

        dialogBinding.submitButton.setOnClickListener {
            val feedbackText = dialogBinding.feedbackEditText.text.toString().trim()
            if (feedbackText.isNotEmpty()) {
                submitFeedback(feedbackText)
                dialog.dismiss()
            } else {
                Toast.makeText(requireContext(), "Please enter your feedback.", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        dialogBinding.cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun submitFeedback(feedbackText: String) {
        val currentUser = auth.currentUser ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Toast.makeText(
                requireContext(),
                "Failed to submit feedback: Location not found",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val feedback = hashMapOf(
            "userId" to currentUser.uid,
            "feedback" to feedbackText,
            "timestamp" to FieldValue.serverTimestamp()
        )

        firestore.collection("locations").document(locationId).collection("feedbacks").add(feedback)
            .addOnSuccessListener {
                Toast.makeText(
                    requireContext(),
                    "Feedback submitted successfully.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed to submit feedback: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        balanceListener?.remove()
        _binding = null
    }
}
