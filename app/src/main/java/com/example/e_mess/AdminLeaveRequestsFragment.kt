package com.example.e_mess

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.e_mess.databinding.FragmentAdminLeaveRequestsBinding
import com.example.e_mess.databinding.ItemLeaveRequestBinding
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class AdminLeaveRequestsFragment : Fragment() {

    private var _binding: FragmentAdminLeaveRequestsBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var adapter: LeaveRequestAdapter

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
        setupRecyclerView()
        fetchLeaveRequests()
    }

    private fun setupRecyclerView() {
        adapter = LeaveRequestAdapter {
            request, status -> updateLeaveRequestStatus(request, status)
        }
        binding.rvLeaveRequests.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLeaveRequests.adapter = adapter
    }

    private fun fetchLeaveRequests() {
        binding.progressBar.visibility = View.VISIBLE
        firestore.collection("leave_requests")
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener { documents ->
                binding.progressBar.visibility = View.GONE
                adapter.submitList(documents.documents)
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                Toast.makeText(requireContext(), "Failed to fetch leave requests: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateLeaveRequestStatus(request: DocumentSnapshot, newStatus: String) {
        firestore.collection("leave_requests").document(request.id)
            .update("status", newStatus)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Request ${newStatus.replaceFirstChar { it.uppercase() }}", Toast.LENGTH_SHORT).show()
                fetchLeaveRequests() // Refresh the list
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Failed to update status: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class LeaveRequestAdapter(
    private val onAction: (DocumentSnapshot, String) -> Unit
) : RecyclerView.Adapter<LeaveRequestAdapter.ViewHolder>() {

    private var requests: List<DocumentSnapshot> = emptyList()

    fun submitList(newRequests: List<DocumentSnapshot>) {
        requests = newRequests
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLeaveRequestBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(requests[position])
    }

    override fun getItemCount() = requests.size

    inner class ViewHolder(private val binding: ItemLeaveRequestBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(request: DocumentSnapshot) {
            binding.tvStudentName.text = request.getString("student_name") ?: "Unknown"
            binding.tvLeaveDates.text = "${request.getString("start_date")} to ${request.getString("end_date")}"
            binding.tvLeaveReason.text = "Reason: ${request.getString("reason")}"

            binding.btnApprove.setOnClickListener {
                onAction(request, "approved")
            }
            binding.btnReject.setOnClickListener {
                onAction(request, "rejected")
            }
        }
    }
}
