package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.AdminDashboardFragment.Companion.ARG_LOCATION_ID
import com.abhinav.shivshakti.databinding.FragmentAdminAttendanceBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminAttendanceFragment : Fragment() {

    private var _binding: FragmentAdminAttendanceBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var attendanceAdapter: AdminAttendanceAdapter
    private var allUsers = listOf<UserAttendance>()
    private lateinit var sessionManager: SessionManager
    private var locationId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            locationId = it.getString(ARG_LOCATION_ID)
        }
        sessionManager = SessionManager(requireContext())
        if (locationId == null) {
            locationId = sessionManager.getLocationId()
        }
    }
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        _binding = FragmentAdminAttendanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (activity as? AppCompatActivity)?.setSupportActionBar(binding.toolbar)

        firestore = FirebaseFirestore.getInstance()

        if (locationId == null) {
            Log.e("AdminAttendanceFragment", "Location ID not found.")
            binding.progressBar.visibility = View.GONE
            binding.tvNoAttendance.text = "Location ID not found."
            binding.tvNoAttendance.visibility = View.VISIBLE
            return
        }

        setupRecyclerView()
        fetchData()
    }

    private fun setupRecyclerView() {
        attendanceAdapter = AdminAttendanceAdapter(locationId!!)
        binding.rvAttendanceList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAttendanceList.adapter = attendanceAdapter
    }

    private fun setupBatchFilter() {
        val batches = allUsers.mapNotNull { it.batch }.toSortedSet()
        val batchesWithAll = listOf("All") + batches
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            batchesWithAll
        )
        binding.actvBatchFilter.setAdapter(adapter)

        binding.actvBatchFilter.setOnItemClickListener { _, _, position, _ ->
            filterByBatch(batchesWithAll[position])
        }
    }

    private fun fetchData() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvAttendanceList.visibility = View.GONE
        binding.tvNoAttendance.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val usersSnapshot =
                    firestore.collection("locations").document(locationId!!).collection("users")
                        .whereEqualTo("role", "User").get().await()

                allUsers = usersSnapshot.documents.map { userDoc ->
                    val userId = userDoc.id
                    val name = userDoc.getString("name") ?: ""
                    val batch = userDoc.getString("batch") ?: ""

                    val attendanceDoc = firestore.collection("locations").document(locationId!!)
                        .collection("student_attendance").document(userId).get().await()

                    val status = if (attendanceDoc.exists()) {
                        val attendanceHistory = attendanceDoc.get("attendance") as? List<*>
                        val todayEntry =
                            attendanceHistory?.find { it is Map<*, *> && it["date"] == todayStr } as? Map<*, *>
                        todayEntry?.get("status") as? String ?: "Unmarked"
                    } else {
                        "Unmarked"
                    }

                    UserAttendance(userId, name, batch, status.replaceFirstChar { it.uppercase() })
                }

                updateSummary()
                setupBatchFilter()
                filterByBatch("All")

            } catch (e: Exception) {
                Log.e("AdminAttendanceFragment", "Error fetching data", e)
                updateNoAttendanceMessage()
            } finally {
                if (_binding != null) {
                    binding.progressBar.visibility = View.GONE
                }
            }
        }
    }

    private fun updateSummary() {
        if (_binding == null) return
        val presentCount = allUsers.count { it.status.equals("Present", ignoreCase = true) }
        val leaveCount = allUsers.count { it.status.equals("Leave", ignoreCase = true) }
        val absentCount = allUsers.size - presentCount - leaveCount

        binding.tvPresentCount.text = getString(R.string.present_count, presentCount)
        binding.tvAbsentCount.text = getString(R.string.absent_count, absentCount)
        binding.tvLeaveCount.text = getString(R.string.leave_count, leaveCount)
    }

    private fun filterByBatch(batch: String) {
        if (_binding == null) return
        val filteredList = if (batch == "All") {
            allUsers
        } else {
            allUsers.filter { it.batch == batch }
        }
        attendanceAdapter.submitList(filteredList) {
            if (_binding != null) {
                updateNoAttendanceMessage()
            }
        }
    }

    private fun updateNoAttendanceMessage() {
        if (_binding == null) return
        Log.d(
            "AdminAttendanceFragment",
            "updateNoAttendanceMessage called. Item count: ${attendanceAdapter.itemCount}"
        )
        if (attendanceAdapter.itemCount == 0) {
            binding.tvNoAttendance.visibility = View.VISIBLE
            binding.rvAttendanceList.visibility = View.GONE
            Log.d(
                "AdminAttendanceFragment",
                "RecyclerView visibility: GONE, NoAttendance visibility: VISIBLE"
            )
        } else {
            binding.tvNoAttendance.visibility = View.GONE
            binding.rvAttendanceList.visibility = View.VISIBLE
            Log.d(
                "AdminAttendanceFragment",
                "RecyclerView visibility: VISIBLE, NoAttendance visibility: GONE"
            )
            binding.rvAttendanceList.post {
                if (_binding != null) {
                    Log.d(
                        "AdminAttendanceFragment",
                        "RecyclerView height after layout: ${binding.rvAttendanceList.height}"
                    )
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
