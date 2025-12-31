package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.databinding.FragmentAdminAddPaymentBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.util.Date

class AdminAddPaymentFragment : Fragment() {

    private var _binding: FragmentAdminAddPaymentBinding? = null
    private val binding get() = _binding!!

    private lateinit var db: FirebaseFirestore
    private val args: AdminAddPaymentFragmentArgs by navArgs()
    private lateinit var paymentHistoryAdapter: PaymentHistoryAdapter
    private val paymentList = mutableListOf<Payment>()
    private lateinit var sessionManager: SessionManager
    private var balanceListener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminAddPaymentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())

        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }

        setupRecyclerView()
        fetchUserDetails()
        fetchPaymentHistory()
        listenForBalanceUpdates()

        binding.btnAddPayment.setOnClickListener {
            val amount = binding.etAmount.text.toString().trim()
            val selectedChipId = binding.cgPaymentMethod.checkedChipId

            val paymentMethod = when (selectedChipId) {
                binding.chipCash.id -> "Cash"
                binding.chipUpi.id -> "UPI"
                else -> null
            }

            if (amount.isNotEmpty() && paymentMethod != null) {
                binding.etAmountLayout.error = null
                addPayment(amount, paymentMethod)
            } else if (amount.isEmpty()) {
                binding.etAmountLayout.error = "Please enter an amount"
            } else {
                Toast.makeText(context, "Please select a payment method", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupRecyclerView() {
        paymentHistoryAdapter = PaymentHistoryAdapter(paymentList)
        binding.rvPaymentHistory.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = paymentHistoryAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun fetchUserDetails() {
        val locationId = sessionManager.getLocationId() ?: return
        db.collection("locations").document(locationId).collection("users").document(args.userId)
            .get()
            .addOnSuccessListener { document ->
                if (document != null) {
                    binding.tvUserName.text = document.getString("name")
                    binding.tvUserEmail.text = document.getString("email")
                } else {
                    Toast.makeText(context, "Failed to get user details", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { exception ->
                Toast.makeText(
                    context,
                    "Error getting user details: ${exception.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun listenForBalanceUpdates() {
        val locationId = sessionManager.getLocationId()
        if (locationId == null) {
            binding.tvBalanceAmount.text = "Error"
            Log.e("AdminAddPaymentFragment", "Location ID not found in session.")
            return
        }

        balanceListener = db.collection("locations").document(locationId).collection("users")
            .document(args.userId)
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
        val locationId = sessionManager.getLocationId() ?: return
        db.collection("locations").document(locationId).collection("users").document(args.userId)
            .collection("payments")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { documents ->
                paymentList.clear()
                for (document in documents) {
                    val amount = document.getDouble("amount")
                    val paymentMethod = document.getString("paymentMethod")
                    val adminName = document.getString("adminName")
                    val finalTimestamp = when (val timestampField = document.get("timestamp")) {
                        is com.google.firebase.Timestamp -> timestampField
                        is Long -> com.google.firebase.Timestamp(Date(timestampField))
                        else -> null
                    }
                    paymentList.add(Payment(amount, finalTimestamp, paymentMethod, adminName))
                }
                paymentHistoryAdapter.notifyDataSetChanged()
            }
            .addOnFailureListener { exception ->
                Toast.makeText(
                    context,
                    "Error getting payment history: ${exception.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun addPayment(amount: String, paymentMethod: String) {
        val adminName = sessionManager.getUserName()
        val locationId = sessionManager.getLocationId()
        if (adminName == null || locationId == null) {
            Toast.makeText(context, "Error: Admin details not found in session", Toast.LENGTH_SHORT)
                .show()
            return
        }

        binding.btnAddPayment.isEnabled = false

        val payment = hashMapOf(
            "amount" to amount.toDouble(),
            "timestamp" to FieldValue.serverTimestamp(),
            "paymentMethod" to paymentMethod,
            "adminName" to adminName
        )

        val userPaymentsRef = db.collection("locations").document(locationId).collection("users")
            .document(args.userId)

        db.runTransaction { transaction ->
            // Add payment to the payments subcollection
            transaction.set(userPaymentsRef.collection("payments").document(), payment)

            // Update the user's balance
            transaction.update(userPaymentsRef, "balance", FieldValue.increment(amount.toDouble()))

            null
        }.addOnSuccessListener {
            Toast.makeText(context, "Payment added successfully", Toast.LENGTH_SHORT).show()

            // Create a local Payment object to avoid re-fetching the whole list
            val newPayment = Payment(
                amount.toDouble(),
                com.google.firebase.Timestamp(Date()), // Use local timestamp, it will be sorted correctly on next full fetch
                paymentMethod,
                adminName
            )
            paymentList.add(0, newPayment)
            paymentHistoryAdapter.notifyItemInserted(0)
            binding.rvPaymentHistory.scrollToPosition(0)

            binding.etAmount.text?.clear()
            binding.cgPaymentMethod.clearCheck()
            binding.btnAddPayment.isEnabled = true
        }.addOnFailureListener { e ->
            Toast.makeText(context, "Error adding payment: ${e.message}", Toast.LENGTH_SHORT).show()
            binding.btnAddPayment.isEnabled = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        balanceListener?.remove()
        _binding = null
    }
}
