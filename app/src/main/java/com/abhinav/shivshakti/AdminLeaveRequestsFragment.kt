package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abhinav.shivshakti.databinding.FragmentAdminLeaveRequestsBinding
import com.abhinav.shivshakti.databinding.ItemLeaveRequestBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class LeaveRequestItem(val request: DocumentSnapshot, val userName: String)

@Suppress("UNCHECKED_CAST")
class AdminLeaveRequestsFragment : Fragment() {

    private var _binding: FragmentAdminLeaveRequestsBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var adapter: LeaveRequestAdapter
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminLeaveRequestsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())
        setupRecyclerView()
        fetchLeaveRequests()
    }

    private fun setupRecyclerView() {
        adapter = LeaveRequestAdapter { request, status ->
            updateLeaveRequestStatus(request, status)
        }
        binding.rvLeaveRequests.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLeaveRequests.adapter = adapter
    }

    private fun fetchLeaveRequests() {
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            val locationId = sessionManager.getLocationId()

            if (locationId == null) {
                Log.e("AdminLeaveRequests", "Location ID not found.")
                adapter.submitList(emptyList())
                binding.progressBar.visibility = View.GONE
                return@launch
            }

            runCatching {
                // Fetch leave requests (single query)
                val requestsSnapshot = firestore.collection("locations")
                    .document(locationId)
                    .collection("leave_requests")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .get()
                    .await()

                val userIds = requestsSnapshot.documents
                    .mapNotNull { it.getString("student_id") }
                    .distinct()

                val userMap = mutableMapOf<String, String>()

                if (userIds.isNotEmpty()) {
                    // 🔥 Break into batches of 10 (Firestore IN limit)
                    val batches = userIds.chunked(10)

                    // Run queries in parallel for speed
                    val tasks = batches.map { batch ->
                        async {
                            firestore.collection("locations").document(locationId)
                                .collection("users")
                                .whereIn(FieldPath.documentId(), batch)
                                .get()
                                .await()
                        }
                    }

                    // Collect results from parallel tasks
                    tasks.awaitAll().forEach { snapshot ->
                        snapshot.documents.forEach { doc ->
                            userMap[doc.id] = doc.getString("name") ?: "Unknown"
                        }
                    }
                }

                // Build list for adapter
                val leaveRequestItems = requestsSnapshot.documents.map { doc ->
                    val userId = doc.getString("student_id") ?: ""
                    val userName = userMap[userId] ?: "Unknown"
                    LeaveRequestItem(doc, userName)
                }

                adapter.submitList(leaveRequestItems)
            }.onFailure { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()

                adapter.submitList(emptyList())
            }

            binding.progressBar.visibility = View.GONE
        }
    }


    private fun updateLeaveRequestStatus(request: DocumentSnapshot, newStatus: String) {
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Toast.makeText(requireContext(), "Location not found", Toast.LENGTH_SHORT).show()
            return
        }

        val studentId = request.getString("student_id")
        if (studentId == null) {
            Toast.makeText(requireContext(), "Student ID missing", Toast.LENGTH_SHORT).show()
            return
        }

        // Heavy objects – create once
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

        lifecycleScope.launch {
            try {
                val leaveRequestRef = firestore.collection("locations")
                    .document(locationId)
                    .collection("leave_requests")
                    .document(request.id)

                // Simple case: rejected
                if (newStatus != "approved") {
                    leaveRequestRef.update("status", newStatus).await()

                    Toast.makeText(
                        requireContext(),
                        "Request ${newStatus.replaceFirstChar { it.uppercase() }}",
                        Toast.LENGTH_SHORT
                    ).show()

                    fetchLeaveRequests()
                    return@launch
                }

                // APPROVED CASE
                val studentAttendanceRef = firestore.collection("locations")
                    .document(locationId)
                    .collection("student_attendance")
                    .document(studentId)

                val startDateStr = request.getString("start_date")
                val endDateStr = request.getString("end_date")

                if (startDateStr == null || endDateStr == null) {
                    Toast.makeText(requireContext(), "Invalid date range", Toast.LENGTH_SHORT)
                        .show()
                    return@launch
                }

                val startDate = dateFormat.parse(startDateStr)!!
                val endDate = dateFormat.parse(endDateStr)!!

                // Generate all dates within the range
                val datesToUpdate = buildList {
                    val cal = Calendar.getInstance()
                    cal.time = startDate
                    while (!cal.time.after(endDate)) {
                        add(dateFormat.format(cal.time))
                        cal.add(Calendar.DATE, 1)
                    }
                }

                // Run in a Firestore Transaction
                firestore.runTransaction { tx ->
                    // --- PRE-TRANSACTION SETUP ---
                    val studentDoc = tx.get(studentAttendanceRef)
                    val updateTime = timeFormat.format(Date())
                    val todayDateStr = dateFormat.format(Date())

                    // --- 1. UPDATE LEAVE REQUEST ---
                    tx.update(leaveRequestRef, "status", "approved")

                    // --- 2. UPDATE STUDENT'S PERSONAL ATTENDANCE RECORD ---
                    val oldHistory =
                        (studentDoc.get("attendance") as? List<Map<String, Any>>) ?: emptyList()

                    val newHistory = oldHistory
                        .filterNot { datesToUpdate.contains(it["date"]) }
                        .toMutableList()
                    datesToUpdate.forEach { date ->
                        newHistory.add(
                            mapOf(
                                "date" to date,
                                "status" to "leave",
                                "time" to updateTime
                            )
                        )
                    }

                    tx.set(
                        studentAttendanceRef,
                        mapOf("attendance" to newHistory),
                        SetOptions.merge()
                    )

                    // --- 3. UPDATE DAILY ATTENDANCE FOR TODAY IF IT'S A LEAVE DATE ---
                    if (datesToUpdate.contains(todayDateStr)) {
                        val dailyRef = firestore.collection("locations")
                            .document(locationId)
                            .collection("attendance_daily")
                            .document(todayDateStr)

                        val dailyDoc = tx.get(dailyRef) // Read inside transaction

                        // Remove student from other lists
                        val presentStudents =
                            (dailyDoc.get("present_students") as? List<Map<String, Any>>)?.filterNot { it["student_id"] == studentId }
                                ?: emptyList()
                        val absentStudents =
                            (dailyDoc.get("absent_students") as? List<Map<String, Any>>)?.filterNot { it["student_id"] == studentId }
                                ?: emptyList()
                        val holidayStudents =
                            (dailyDoc.get("holiday_students") as? List<Map<String, Any>>)?.filterNot { it["student_id"] == studentId }
                                ?: emptyList()

                        // Add student to the leave list
                        val leaveStudents =
                            (dailyDoc.get("leave_students") as? List<Map<String, Any>>)?.toMutableList()
                                ?: mutableListOf()
                        if (leaveStudents.none { it["student_id"] == studentId }) {
                            leaveStudents.add(
                                mapOf(
                                    "student_id" to studentId,
                                    "time" to updateTime
                                )
                            )
                        }

                        // Prepare complete update data for the daily document
                        val dailyUpdateData = mapOf(
                            "date" to todayDateStr,
                            "present_students" to presentStudents,
                            "present_count" to presentStudents.size,
                            "absent_students" to absentStudents,
                            "absent_count" to absentStudents.size,
                            "holiday_students" to holidayStudents,
                            "holiday_count" to holidayStudents.size,
                            "leave_students" to leaveStudents,
                            "leave_count" to leaveStudents.size
                        )

                        tx.set(dailyRef, dailyUpdateData, SetOptions.merge())
                    }
                    null // Transaction success
                }.await()

                Toast.makeText(
                    requireContext(),
                    "Leave approved & attendance updated.",
                    Toast.LENGTH_SHORT
                ).show()
                fetchLeaveRequests()

            } catch (e: Exception) {
                Log.e("AdminLeaveRequests", "Error updating status", e)
                Toast.makeText(
                    requireContext(),
                    "Failed to update status: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class LeaveRequestAdapter(
    private val onAction: (DocumentSnapshot, String) -> Unit
) : ListAdapter<LeaveRequestItem, LeaveRequestAdapter.ViewHolder>(LeaveRequestDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding =
            ItemLeaveRequestBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemLeaveRequestBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(leaveRequestItem: LeaveRequestItem) {
            val request = leaveRequestItem.request
            binding.tvStudentName.text = leaveRequestItem.userName
            binding.tvLeaveDates.text =
                "${request.getString("start_date")} to ${request.getString("end_date")}"
            binding.tvLeaveReason.text = "Reason: ${request.getString("reason")}"

            val status = request.getString("status")
            binding.tvStatus.text = status?.replaceFirstChar { it.uppercase() } ?: ""
            binding.tvStatus.visibility = View.VISIBLE

            when (status) {
                "pending" -> {
                    binding.tvStatus.setTextColor(
                        ContextCompat.getColor(
                            itemView.context,
                            R.color.status_pending
                        )
                    )
                    binding.btnApprove.visibility = View.VISIBLE
                    binding.btnReject.visibility = View.VISIBLE
                }

                "approved" -> {
                    binding.tvStatus.setTextColor(
                        ContextCompat.getColor(
                            itemView.context,
                            R.color.status_present
                        )
                    )
                    binding.btnApprove.visibility = View.GONE
                    binding.btnReject.visibility = View.GONE
                }

                "rejected" -> {
                    binding.tvStatus.setTextColor(
                        ContextCompat.getColor(
                            itemView.context,
                            R.color.status_absent
                        )
                    )
                    binding.btnApprove.visibility = View.GONE
                    binding.btnReject.visibility = View.GONE
                }

                else -> {
                    binding.tvStatus.visibility = View.GONE
                    binding.btnApprove.visibility = View.GONE
                    binding.btnReject.visibility = View.GONE
                }
            }

            binding.btnApprove.setOnClickListener {
                onAction(request, "approved")
            }
            binding.btnReject.setOnClickListener {
                onAction(request, "rejected")
            }
        }
    }
}

class LeaveRequestDiffCallback : DiffUtil.ItemCallback<LeaveRequestItem>() {
    override fun areItemsTheSame(oldItem: LeaveRequestItem, newItem: LeaveRequestItem): Boolean {
        return oldItem.request.id == newItem.request.id
    }

    override fun areContentsTheSame(oldItem: LeaveRequestItem, newItem: LeaveRequestItem): Boolean {
        return oldItem == newItem
    }
}
