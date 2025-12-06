package com.example.e_mess

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.e_mess.databinding.FragmentAttendanceBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.DayViewDecorator
import com.prolificinteractive.materialcalendarview.DayViewFacade
import com.prolificinteractive.materialcalendarview.spans.DotSpan
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale


class AttendanceFragment : Fragment() {

    private var _binding: FragmentAttendanceBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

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

        fetchAllData()

        binding.btnRequestLeave.setOnClickListener {
            showLeaveRequestDialog()
        }

        binding.btnMarkAttendance.setOnClickListener {
            markAttendanceForToday()
        }

        binding.btnViewLeaveStatus.setOnClickListener {
            showLeaveStatusDialog()
        }
    }

    private fun fetchAllData() {
        val currentUser = auth.currentUser ?: return

        val presentDates = mutableSetOf<CalendarDay>()
        val pendingLeaveDates = mutableSetOf<CalendarDay>()
        val approvedLeaveDates = mutableSetOf<CalendarDay>()
        val allMarkedDays = mutableSetOf<CalendarDay>()

        firestore.collection("leave_requests").whereEqualTo("student_id", currentUser.uid).get()
            .addOnSuccessListener { leaveDocs ->
                this.leaveRequests = leaveDocs.documents
                var isTodayOnLeave = false
                leaveDocs.forEach { doc ->
                    try {
                        val startDateStr = doc.getString("start_date")!!
                        val endDateStr = doc.getString("end_date")!!
                        val status = doc.getString("status")!!

                        var currentDate = CalendarDay.from(dateFormat.parse(startDateStr))
                        val endDate = CalendarDay.from(dateFormat.parse(endDateStr))

                        while (!currentDate.isAfter(endDate)) {
                            allMarkedDays.add(currentDate)
                            if (currentDate == CalendarDay.today()) isTodayOnLeave = true

                            if (status == "pending") {
                                pendingLeaveDates.add(currentDate)
                            } else if (status == "approved") {
                                approvedLeaveDates.add(currentDate)
                            }
                            val cal = currentDate.calendar
                            cal.add(Calendar.DAY_OF_YEAR, 1)
                            currentDate = CalendarDay.from(cal)
                        }
                    } catch (e: Exception) { /* Handle parsing error */ }
                }

                firestore.collection("attendance_student").document(currentUser.uid).get()
                    .addOnSuccessListener { document ->
                        if (document.exists()) {
                            val attendanceHistory = document.get("attendance") as? List<Map<String, Any>>
                            attendanceHistory?.forEach { record ->
                                if (record["status"] == "Present") {
                                    try {
                                        val date = dateFormat.parse(record["date"] as String)!!
                                        val day = CalendarDay.from(date)
                                        allMarkedDays.add(day)
                                        presentDates.add(day)
                                    } catch (e: Exception) { /* Ignore parse error */ }
                                }
                            }
                        }

                        val isTodayMarked = presentDates.contains(CalendarDay.today()) || isTodayOnLeave
                        binding.btnMarkAttendance.isEnabled = !isTodayMarked

                        pendingLeaveDates.removeAll(presentDates)
                        approvedLeaveDates.removeAll(presentDates)

                        val absentDates = inferAbsentDays(allMarkedDays)
                        updateCalendar(presentDates.toList(), absentDates, pendingLeaveDates.toList(), approvedLeaveDates.toList())
                    }
            }
    }

    // In D:/My_Projects/E-Mess/app/src/main/java/com/example/e_mess/AttendanceFragment.kt

    private fun inferAbsentDays(allMarkedDays: Set<CalendarDay>): List<CalendarDay> {
        if (allMarkedDays.isEmpty()) return emptyList()

        val absentDates = mutableListOf<CalendarDay>()
        val today = CalendarDay.today()

        // FIX: Find minimum using custom comparator
        val firstDay = allMarkedDays.minByOrNull { it.date.time } ?: return emptyList()

        // Compare using the underlying Date
        if (firstDay.date.after(today.date)) return emptyList()

        var dateIterator = firstDay

        while (dateIterator.date.before(today.date)) {

            if (!allMarkedDays.contains(dateIterator)) {
                absentDates.add(dateIterator)
            }

            // increment by 1 day using Calendar
            val calendar = Calendar.getInstance().apply {
                time = dateIterator.date
                add(Calendar.DAY_OF_YEAR, 1)
            }

            dateIterator = CalendarDay.from(calendar)
        }

        return absentDates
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

    private fun submitLeaveRequest(start: Calendar, end: Calendar, reason: String?) {
        val currentUser = auth.currentUser ?: return

        firestore.collection("leave_requests")
            .whereEqualTo("student_id", currentUser.uid)
            .get()
            .addOnSuccessListener { documents ->
                val newStart = start.time
                val newEnd = end.time
                var overlap = false
                for (doc in documents) {
                    val existingStart = dateFormat.parse(doc.getString("start_date")!!)
                    val existingEnd = dateFormat.parse(doc.getString("end_date")!!)
                    if (newStart.before(existingEnd) && newEnd.after(existingStart)) {
                        overlap = true
                        break
                    }
                }

                if (overlap) {
                    Toast.makeText(requireContext(), "Cannot submit overlapping leave requests.", Toast.LENGTH_SHORT).show()
                } else {
                    val leaveRequest = hashMapOf(
                        "student_id" to currentUser.uid,
                        "start_date" to dateFormat.format(start.time),
                        "end_date" to dateFormat.format(end.time),
                        "reason" to (reason ?: ""),
                        "status" to "pending",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                    firestore.collection("leave_requests").add(leaveRequest)
                        .addOnSuccessListener {
                            Toast.makeText(requireContext(), "Leave request submitted.", Toast.LENGTH_SHORT).show()
                            fetchAllData()
                        }
                }
            }
    }

    private fun markAttendanceForToday() {
        val currentUser = auth.currentUser ?: return
        val today = Date()
        val todayStr = dateFormat.format(today)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
        val timeStr = timeFormat.format(today)

        val batch = firestore.batch()

        val studentDocRef = firestore.collection("attendance_student").document(currentUser.uid)
        val studentAttendanceEntry = mapOf("date" to todayStr, "status" to "Present")
        batch.set(studentDocRef, mapOf("attendance" to FieldValue.arrayUnion(studentAttendanceEntry)), SetOptions.merge())

        val dailyDocRef = firestore.collection("attendance_daily").document(todayStr)
        val dailyAttendanceEntry = mapOf("student_id" to currentUser.uid, "time" to timeStr)
        batch.set(dailyDocRef, mapOf("date" to todayStr, "present_students" to FieldValue.arrayUnion(dailyAttendanceEntry), "present_count" to FieldValue.increment(1)), SetOptions.merge())

        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Attendance marked for today!", Toast.LENGTH_SHORT).show()
                fetchAllData()
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Failed to mark attendance: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateCalendar(
        presentDates: List<CalendarDay>,
        absentDates: List<CalendarDay>,
        pendingLeaveDates: List<CalendarDay>,
        approvedLeaveDates: List<CalendarDay>
    ) {
        binding.calendarView.removeDecorators()
        val decorators = listOf(
            EventDecorator(requireContext(), android.R.color.holo_green_dark, presentDates),
            EventDecorator(requireContext(), android.R.color.holo_red_dark, absentDates),
            EventDecorator(requireContext(), android.R.color.holo_orange_dark, pendingLeaveDates),
            EventDecorator(requireContext(), android.R.color.holo_blue_dark, approvedLeaveDates)
        )
        binding.calendarView.addDecorators(decorators)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class EventDecorator(private val context: Context, private val color: Int, private val dates: Collection<CalendarDay>) : DayViewDecorator {
    override fun shouldDecorate(day: CalendarDay): Boolean {
        return dates.contains(day)
    }

    override fun decorate(view: DayViewFacade) {
        view.addSpan(DotSpan(10f, context.getColor(color)))
    }
}
