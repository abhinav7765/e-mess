package com.example.e_mess

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.e_mess.databinding.DialogLeaveBinding
import java.util.Calendar

class LeaveDialogFragment(
    private val onSubmit: (start: Calendar, end: Calendar, reason: String?) -> Unit
) : DialogFragment() {

    private lateinit var binding: DialogLeaveBinding

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        binding = DialogLeaveBinding.inflate(LayoutInflater.from(context))

        val builder = AlertDialog.Builder(requireContext())
        builder.setView(binding.root)
        builder.setTitle("Request Leave")

        // Set the minimum date for the pickers to tomorrow
        val tomorrow = Calendar.getInstance()
        tomorrow.add(Calendar.DAY_OF_YEAR, 1)
        binding.dpStart.minDate = tomorrow.timeInMillis
        binding.dpEnd.minDate = tomorrow.timeInMillis

        binding.btnSubmit.setOnClickListener {
            val startCalendar = Calendar.getInstance().apply {
                set(binding.dpStart.year, binding.dpStart.month, binding.dpStart.dayOfMonth)
            }
            val endCalendar = Calendar.getInstance().apply {
                set(binding.dpEnd.year, binding.dpEnd.month, binding.dpEnd.dayOfMonth)
            }

            if (endCalendar.before(startCalendar)) {
                Toast.makeText(context, "End date cannot be before start date", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val reason = binding.etReason.text.toString().trim().takeIf { it.isNotEmpty() }
            onSubmit(startCalendar, endCalendar, reason)
            dismiss()
        }

        return builder.create()
    }
}
