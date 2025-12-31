package com.abhinav.shivshakti

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.navArgs
import com.abhinav.shivshakti.databinding.FragmentAdminUserAttendanceBinding
import com.abhinav.shivshakti.databinding.LegendItemBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.DayViewDecorator
import com.prolificinteractive.materialcalendarview.DayViewFacade
import com.prolificinteractive.materialcalendarview.MaterialCalendarView
import com.prolificinteractive.materialcalendarview.spans.DotSpan
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("UNCHECKED_CAST")
class AdminUserAttendanceFragment : Fragment() {

    private var _binding: FragmentAdminUserAttendanceBinding? = null
    private val binding get() = _binding!!

    private val args: AdminUserAttendanceFragmentArgs by navArgs()
    private lateinit var firestore: FirebaseFirestore
    private lateinit var sessionManager: SessionManager
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private var attendanceData = mutableMapOf<CalendarDay, String>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminUserAttendanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())

        binding.calendarView.selectionMode = MaterialCalendarView.SELECTION_MODE_SINGLE

        fetchAttendanceData()

        setupLegend()

        binding.btnEditAttendance.setOnClickListener {
            val selectedDate = binding.calendarView.selectedDate
            if (selectedDate != null) {
                showEditAttendanceDialog(selectedDate)
            } else {
                Toast.makeText(requireContext(), "Please select a date to edit", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        binding.calendarView.setOnDateChangedListener { _, date, _ ->
            binding.calendarView.selectedDate = date
        }

        binding.calendarView.setOnMonthChangedListener { _, date ->
            updateMonthlySummary(date.month)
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

    private fun fetchAttendanceData() {
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            Log.e("AdminUserAttendance", "Location ID not found in session.")
            return
        }

        lifecycleScope.launch {
            try {
                val presentDates = mutableSetOf<CalendarDay>()
                val absentDates = mutableSetOf<CalendarDay>()
                val onLeaveDates = mutableSetOf<CalendarDay>()
                val pendingLeaveDates = mutableSetOf<CalendarDay>()
                val holidayDates = mutableSetOf<CalendarDay>()
                attendanceData.clear()

                val attendanceDoc = firestore.collection("locations").document(locationId)
                    .collection("student_attendance").document(args.userId).get().await()

                if (attendanceDoc.exists()) {
                    val attendanceHistory =
                        attendanceDoc.get("attendance") as? List<Map<String, Any>>
                    attendanceHistory?.forEach { record ->
                        try {
                            val date = dateFormat.parse(record["date"] as String)!!
                            val day = CalendarDay.from(date)
                            val status = record["status"] as String

                            when (status) {
                                "present" -> {
                                    presentDates.add(day)
                                    attendanceData[day] = "Present"
                                }

                                "absent" -> {
                                    absentDates.add(day)
                                    attendanceData[day] = "Absent"
                                }

                                "leave" -> {
                                    onLeaveDates.add(day)
                                    attendanceData[day] = "On Leave"
                                }

                                "Holiday" -> {
                                    holidayDates.add(day)
                                    attendanceData[day] = "Holiday"
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("AdminUserAttendance", "Error parsing attendance record date", e)
                        }
                    }
                }

                val leaveDocs = firestore.collection("locations").document(locationId)
                    .collection("leave_requests").whereEqualTo("student_id", args.userId).get()
                    .await()

                leaveDocs.forEach { doc ->
                    try {
                        if (doc.getString("status") == "pending") {
                            val startDateStr = doc.getString("start_date")!!
                            val endDateStr = doc.getString("end_date")!!

                            var currentDate = CalendarDay.from(dateFormat.parse(startDateStr))
                            val endDate = CalendarDay.from(dateFormat.parse(endDateStr))

                            while (!currentDate.isAfter(endDate)) {
                                pendingLeaveDates.add(currentDate)
                                attendanceData[currentDate] = "Pending"
                                val cal = currentDate.calendar
                                cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                                currentDate = CalendarDay.from(cal)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("AdminUserAttendance", "Error parsing leave request date", e)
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
                updateMonthlySummary(binding.calendarView.currentDate.month)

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

    private fun updateCalendar(
        presentDates: Set<CalendarDay>,
        absentDates: Set<CalendarDay>,
        pendingDates: Set<CalendarDay>,
        onLeaveDates: Set<CalendarDay>,
        holidayDates: Set<CalendarDay>
    ) {
        binding.calendarView.removeDecorators()
        binding.calendarView.addDecorators(
            EventDecorator(requireContext(), R.color.status_present, presentDates),
            EventDecorator(requireContext(), R.color.status_absent, absentDates),
            EventDecorator(requireContext(), R.color.status_on_leave, onLeaveDates),
            EventDecorator(requireContext(), R.color.status_pending, pendingDates),
            EventDecorator(requireContext(), R.color.status_holiday, holidayDates)
        )
    }

    private fun updateMonthlySummary(month: Int) {
        val monthData = attendanceData.filterKeys { it.month == month }
        val presentDays = monthData.filterValues { it == "Present" }.count()
        val absentDays = monthData.filterValues { it == "Absent" }.count()
        val leaveDays = monthData.filterValues { it == "On Leave" }.count()

        binding.tvPresentDays.text = "Present: $presentDays"
        binding.tvAbsentDays.text = "Absent: $absentDays"
        binding.tvLeaveDays.text = "Leave: $leaveDays"
    }

    private fun showEditAttendanceDialog(date: CalendarDay) {
        val statuses = arrayOf("Present", "Absent", "Leave", "Holiday", "Remove")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, statuses)

        AlertDialog.Builder(requireContext())
            .setTitle("Edit Attendance for ${dateFormat.format(date.date)}")
            .setAdapter(adapter) { _, which ->
                val newStatus = statuses[which]
                updateAttendanceInTransaction(date, if (newStatus == "Remove") null else newStatus)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateAttendanceInTransaction(date: CalendarDay, newStatus: String?) {
        val dateStr = dateFormat.format(date.date)
        val locationId = sessionManager.getLocationId() ?: return
        val studentDocRef =
            firestore.collection("locations").document(locationId).collection("student_attendance")
                .document(args.userId)
        val dailyDocRef =
            firestore.collection("locations").document(locationId).collection("attendance_daily")
                .document(dateStr)

        firestore.runTransaction { transaction ->
            val studentDoc = transaction.get(studentDocRef)

            // Update Student Document
            val attendanceHistory =
                studentDoc.get("attendance") as? MutableList<Map<String, Any>> ?: mutableListOf()
            val oldEntry = attendanceHistory.find { it["date"] == dateStr }
            val oldStatus = oldEntry?.get("status") as? String

            if (oldEntry != null) {
                attendanceHistory.remove(oldEntry)
            }
            if (newStatus != null) {
                val newStatusLowerCase = newStatus.lowercase(Locale.US)
                attendanceHistory.add(
                    mapOf(
                        "date" to dateStr,
                        "status" to newStatusLowerCase,
                        "time" to SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                    )
                )
            }
            transaction.set(
                studentDocRef,
                mapOf("attendance" to attendanceHistory),
                SetOptions.merge()
            )

            // Update Daily Document
            if (oldStatus != newStatus) {
                // Decrement count for old status if it was 'Present'
                if (oldStatus == "present") {
                    transaction.update(dailyDocRef, "present_count", FieldValue.increment(-1))
                    val studentToRemove =
                        mapOf("student_id" to args.userId, "time" to (oldEntry?.get("time") ?: ""))
                    transaction.update(
                        dailyDocRef,
                        "present_students",
                        FieldValue.arrayRemove(studentToRemove)
                    )
                }

                // Increment count for new status if it is 'Present'
                if (newStatus == "Present") {
                    val newDailyEntry = mapOf(
                        "student_id" to args.userId,
                        "time" to SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    )
                    transaction.set(
                        dailyDocRef,
                        mapOf(
                            "date" to dateStr,
                            "present_students" to FieldValue.arrayUnion(newDailyEntry),
                            "present_count" to FieldValue.increment(1)
                        ),
                        SetOptions.merge()
                    )
                }
            }

            null
        }.addOnSuccessListener {
            fetchAttendanceData() // Re-fetch all data to ensure consistency
            val message =
                if (newStatus != null) "Attendance updated to $newStatus" else "Attendance removed"
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }.addOnFailureListener {
            Toast.makeText(requireContext(), "Failed to update attendance", Toast.LENGTH_SHORT)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    class EventDecorator(
        private val context: Context,
        private val color: Int,
        private val dates: Collection<CalendarDay>
    ) : DayViewDecorator {
        override fun shouldDecorate(day: CalendarDay): Boolean {
            return dates.contains(day)
        }

        override fun decorate(view: DayViewFacade) {
            view.addSpan(DotSpan(10f, ContextCompat.getColor(context, color)))
        }
    }
}
