package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.databinding.FragmentBuyBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class BuyFragment : Fragment() {

    private var _binding: FragmentBuyBinding? = null
    private val binding get() = _binding!!

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private var balanceListener: ListenerRegistration? = null
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBuyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        sessionManager = SessionManager(requireContext())

        setupRecyclerView()
        listenForBalanceUpdates()
        fetchPaymentHistory()
    }

    private fun setupRecyclerView() {
        binding.recyclerView.layoutManager = LinearLayoutManager(context)
    }

    private fun listenForBalanceUpdates() {
        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            binding.tvBalanceAmount.text = "Error"
            Log.e("BuyFragment", "Location ID not found in session.")
            return
        }

        balanceListener =
            db.collection("locations").document(locationId).collection("users").document(userId)
                .addSnapshotListener { snapshot, e ->
                    if (e != null) {
                        binding.tvBalanceAmount.text = "Error"
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val balance = snapshot.getDouble("balance") ?: 0.0
                        binding.tvBalanceAmount.text = String.format("₹ %.2f", balance)
                        binding.balanceProgressBar.visibility = View.GONE
                    }
                }
    }

    private fun fetchPaymentHistory() {
        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            updateNoPaymentsMessage(true)
            Log.e("BuyFragment", "Location ID not found in session.")
            return
        }

        lifecycleScope.launch {
            try {
                val paymentsSnapshot =
                    db.collection("locations").document(locationId).collection("users")
                        .document(userId).collection("payments").get().await()
                val paymentList = paymentsSnapshot.toObjects(Payment::class.java)
                if (paymentList.isNotEmpty()) {
                    val paymentHistoryAdapter =
                        PaymentHistoryAdapter(paymentList.sortedByDescending { it.timestamp })
                    binding.recyclerView.adapter = paymentHistoryAdapter
                    updateNoPaymentsMessage(false)
                } else {
                    updateNoPaymentsMessage(true)
                }
            } catch (e: Exception) {
                updateNoPaymentsMessage(true)
            }
        }
    }

    private fun updateNoPaymentsMessage(show: Boolean) {
        binding.tvNoPayments.visibility = if (show) View.VISIBLE else View.GONE
        binding.recyclerView.visibility = if (show) View.GONE else View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        balanceListener?.remove()
        _binding = null
    }
}
