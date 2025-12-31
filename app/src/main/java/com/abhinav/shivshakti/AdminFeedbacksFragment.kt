package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.databinding.FragmentAdminFeedbacksBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminFeedbacksFragment : Fragment() {

    private var _binding: FragmentAdminFeedbacksBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var feedbackAdapter: FeedbackAdapter
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminFeedbacksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())
        setupRecyclerView()

        lifecycleScope.launch {
            try {
                val locationId = sessionManager.getLocationId()
                if (locationId == null) {
                    Log.e("AdminFeedbacksFragment", "Location ID not found in session.")
                    return@launch
                }
                val feedbacksSnapshot =
                    firestore.collection("locations").document(locationId).collection("feedbacks")
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .get()
                        .await()
                feedbackAdapter.submitList(feedbacksSnapshot.documents)
            } catch (e: Exception) {
                // Handle exception
            }
        }
    }

    private fun setupRecyclerView() {
        feedbackAdapter = FeedbackAdapter()
        binding.rvFeedbacks.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = feedbackAdapter
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
