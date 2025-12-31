package com.abhinav.shivshakti

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.abhinav.shivshakti.databinding.FragmentAttendanceBinding
import com.abhinav.shivshakti.databinding.LegendItemBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.DayViewDecorator
import com.prolificinteractive.materialcalendarview.DayViewFacade
import com.prolificinteractive.materialcalendarview.spans.DotSpan
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Suppress("UNCHECKED_CAST")
class AttendanceFragment : Fragment() {

    private var _binding: FragmentAttendanceBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var sessionManager: SessionManager

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private var leaveRequests: List<DocumentSnapshot> = listOf()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAttendanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())
        setupLegend()
        fetchAllData()

        binding.btnRequestLeave.setOnClickListener {
            showLeaveRequestDialog()
        }

        binding.btnViewLeaveStatus.setOnClickListener {
            showLeaveStatusDialog()
        }
    }

    private fun setupLegend() {
        setupLegendItem(binding.legendPresent, R.color.status_present, "Present")
        setupLegendItem(binding.legendAbsent, R.color.status_absent, "Absent")
        setupLegendItem(binding.legendOnLeave, R.color.status_on_leave, "On Leave")
        setupLegendItem(binding.legendPending, R.color.status_pending, "Pending")
        setupLegendItem(binding.legendHoliday, R.color.status_holiday, "Holiday")
    }

    private fun setupLegendItem(legendBinding: LegendItemBinding, colorRes: Int, text: String) {
        legendBinding.legendDot.background.setTint(
            ContextCompat.getColor(
                requireContext(),
                colorRes
            )
        )
        legendBinding.legendText.text = text
    }

    private fun fetchAllData() {
        val currentUser = auth.currentUser ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Log.e("AttendanceFragment", "Location ID not found in session.")
            return
        }

        lifecycleScope.launch {
            try {
                val presentDates = mutableSetOf<CalendarDay>()
                val absentDates = mutableSetOf<CalendarDay>()
                val onLeaveDates = mutableSetOf<CalendarDay>()
                val pendingLeaveDates = mutableSetOf<CalendarDay>()
                val holidayDates = mutableSetOf<CalendarDay>()

                val attendanceDoc = firestore.collection("locations").document(locationId)
                    .collection("student_attendance").document(currentUser.uid).get().await()

                if (attendanceDoc.exists()) {
                    val attendanceHistory =
                        attendanceDoc.get("attendance") as? List<Map<String, Any>>
                    attendanceHistory?.forEach { record ->
                        try {
                            val date = dateFormat.parse(record["date"] as String)!!
                            val day = CalendarDay.from(date)
                            val status = record["status"] as String

                            when (status) {
                                "present" -> presentDates.add(day)
                                "absent" -> absentDates.add(day)
                                "leave" -> onLeaveDates.add(day)
                                "Holiday" -> holidayDates.add(day)
                            }
                        } catch (e: Exception) {
                            Log.e("AttendanceFragment", "Error parsing attendance record date", e)
                        }
                    }
                }

                val leaveDocs = firestore.collection("locations").document(locationId)
                    .collection("leave_requests").whereEqualTo("student_id", currentUser.uid).get()
                    .await()
                this@AttendanceFragment.leaveRequests = leaveDocs.documents

                leaveDocs.forEach { doc ->
                    try {
                        if (doc.getString("status") == "pending") {
                            val startDateStr = doc.getString("start_date")!!
                            val endDateStr = doc.getString("end_date")!!

                            var currentDate = CalendarDay.from(dateFormat.parse(startDateStr))
                            val endDate = CalendarDay.from(dateFormat.parse(endDateStr))

                            while (!currentDate.isAfter(endDate)) {
                                pendingLeaveDates.add(currentDate)
                                val cal = currentDate.calendar
                                cal.add(Calendar.DAY_OF_YEAR, 1)
                                currentDate = CalendarDay.from(cal)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("AttendanceFragment", "Error parsing leave request date", e)
                    }
                }

                pendingLeaveDates.removeAll(presentDates)
                onLeaveDates.removeAll(presentDates)

                updateCalendar(
                    presentDates,
                    absentDates,
                    pendingLeaveDates,
                    onLeaveDates,
                    holidayDates
                )

                val presentCount = presentDates.size
                val absentCount = absentDates.size
                val onLeaveCount = onLeaveDates.size
                val totalDays = presentCount + absentCount + onLeaveCount

                binding.tvPresentDays.text = presentCount.toString()
                binding.tvAbsentDays.text = absentCount.toString()
                binding.tvOnLeaveDays.text = onLeaveCount.toString()
                binding.tvTotalDays.text = totalDays.toString()

            } catch (e: Exception) {
                if (context != null) {
                    Toast.makeText(
                        requireContext(),
                        "Failed to fetch data: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun showLeaveStatusDialog() {
        val items = leaveRequests.map { doc ->
            val start = doc.getString("start_date")
            val end = doc.getString("end_date")
            val status = doc.getString("status")?.replaceFirstChar { it.uppercase() }
            "$start to $end: $status"
        }.toTypedArray()

        AlertDialog.Builder(requireContext())
            .setTitle("Leave Request Status")
            .setItems(items, null)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showLeaveRequestDialog() {
        val leaveDialog = LeaveDialogFragment { start, end, reason ->
            submitLeaveRequest(start, end, reason)
        }
        leaveDialog.show(parentFragmentManager, "LeaveDialogFragment")
    }

    private fun submitLeaveRequest(
        start: Calendar,
        end: Calendar,
        reason: String?
    ) {
        val currentUser = auth.currentUser ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Toast.makeText(
                requireContext(),
                "Failed to submit leave request: Location not found",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // Prevent leave requests for past dates
        val today = Calendar.getInstance()
        today.set(Calendar.HOUR_OF_DAY, 0)
        today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0)
        today.set(Calendar.MILLISECOND, 0)

        if (start.before(today)) {
            Toast.makeText(
                requireContext(),
                "Cannot request leave for past dates.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        lifecycleScope.launch {
            try {
                val documents = firestore.collection("locations").document(locationId)
                    .collection("leave_requests")
                    .whereEqualTo("student_id", currentUser.uid)
                    .get().await()

                val newStart = start.time
                val newEnd = end.time
                var overlap = false

                for (doc in documents) {
                    val status = doc.getString("status")
                    if (status == "pending" || status == "approved") {
                        val existingStart = dateFormat.parse(doc.getString("start_date")!!)!!
                        val existingEnd = dateFormat.parse(doc.getString("end_date")!!)!!

                        if (newStart.before(existingEnd) && newEnd.after(existingStart)) {
                            overlap = true
                            break
                        }
                    }
                }

                if (overlap) {
                    Toast.makeText(
                        requireContext(),
                        "Cannot submit overlapping leave requests.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val leaveRequest = hashMapOf(
                        "student_id" to currentUser.uid,
                        "start_date" to dateFormat.format(start.time),
                        "end_date" to dateFormat.format(end.time),
                        "reason" to (reason ?: ""),
                        "status" to "pending",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                    firestore.collection("locations").document(locationId)
                        .collection("leave_requests").add(leaveRequest).await()
                    Toast.makeText(requireContext(), "Leave request submitted.", Toast.LENGTH_SHORT)
                        .show()
                    fetchAllData()
                }
            } catch (e: Exception) {
                if (context != null) {
                    Toast.makeText(
                        requireContext(),
                        "Failed to submit leave request: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }


    private fun updateCalendar(
        presentDates: Collection<CalendarDay>,
        absentDates: Collection<CalendarDay>,
        pendingLeaveDates: Collection<CalendarDay>,
        onLeaveDates: Collection<CalendarDay>,
        holidayDates: Collection<CalendarDay>
    ) {
        binding.calendarView.removeDecorators()
        val decorators = listOf(
            EventDecorator(requireContext(), R.color.status_present, presentDates),
            EventDecorator(requireContext(), R.color.status_absent, absentDates),
            EventDecorator(requireContext(), R.color.status_pending, pendingLeaveDates),
            EventDecorator(requireContext(), R.color.status_on_leave, onLeaveDates),
            EventDecorator(requireContext(), R.color.status_holiday, holidayDates)
        )
        binding.calendarView.addDecorators(decorators)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class EventDecorator(
    private val context: Context,
    private val colorRes: Int,
    private val dates: Collection<CalendarDay>
) : DayViewDecorator {
    override fun shouldDecorate(day: CalendarDay): Boolean {
        return dates.contains(day)
    }

    override fun decorate(view: DayViewFacade) {
        view.addSpan(DotSpan(10f, ContextCompat.getColor(context, colorRes)))
    }
}
