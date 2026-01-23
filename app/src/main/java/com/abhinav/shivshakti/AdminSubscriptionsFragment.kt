package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.adapter.SubscriptionUserAdapter
import com.abhinav.shivshakti.databinding.FragmentAdminSubscriptionsBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminSubscriptionsFragment : Fragment() {

    private var _binding: FragmentAdminSubscriptionsBinding? = null
    private val binding get() = _binding!!
    private lateinit var firestore: FirebaseFirestore
    private lateinit var sessionManager: SessionManager
    private lateinit var adapter: SubscriptionUserAdapter
    private var allUsers = listOf<User>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminSubscriptionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())

        (activity as? AppCompatActivity)?.setSupportActionBar(binding.toolbar)

        setupRecyclerView()
        fetchUsers()
    }

    private fun setupRecyclerView() {
        adapter = SubscriptionUserAdapter { user, isSubscribed ->
            updateSubscription(user, isSubscribed)
        }
        binding.usersRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.usersRecyclerView.adapter = adapter
    }

    private fun fetchUsers() {
        val locationId = sessionManager.getLocationId() ?: return
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val usersSnapshot = firestore.collection("locations").document(locationId)
                    .collection("users").get().await()
                val subscribedUsersSnapshot = firestore.collection("locations").document(locationId)
                    .collection("subscribed_users").get().await()

                val subscribedUids = subscribedUsersSnapshot.documents.map { it.id }.toSet()

                allUsers = usersSnapshot.documents.mapNotNull { document ->
                    document.toObject(User::class.java)?.apply {
                        uid = document.id
                        subscribed = subscribedUids.contains(uid)
                    }
                }

                setupBatchFilter()
                filterUsersByBatch("All")
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Failed to fetch users: ${e.message}", Toast.LENGTH_SHORT).show()
                Log.e("data", e.message.toString())
            } finally {
                binding.progressBar.visibility = View.GONE
                updateNoUsersMessage()
            }
        }
    }

    private fun setupBatchFilter() {
        val batches = allUsers.mapNotNull { it.batch }.distinct().sorted()
        val batchesWithAll = listOf("All") + batches
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            batchesWithAll
        )
        binding.actvBatchFilter.setAdapter(adapter)

        binding.actvBatchFilter.setOnItemClickListener { _, _, position, _ ->
            filterUsersByBatch(batchesWithAll[position])
        }
    }

    private fun filterUsersByBatch(batch: String) {
        val filteredList = if (batch == "All") {
            allUsers
        } else {
            allUsers.filter { it.batch == batch }
        }
        adapter.submitList(filteredList)
        updateNoUsersMessage()
    }

    private fun updateNoUsersMessage() {
        if (adapter.itemCount == 0) {
            binding.tvNoUsers.visibility = View.VISIBLE
            binding.usersRecyclerView.visibility = View.GONE
        } else {
            binding.tvNoUsers.visibility = View.GONE
            binding.usersRecyclerView.visibility = View.VISIBLE
        }
    }

    private fun updateSubscription(user: User, isSubscribed: Boolean) {
        val locationId = sessionManager.getLocationId() ?: return
        val subscribedUserDocRef = firestore.collection("locations").document(locationId)
            .collection("subscribed_users").document(user.uid)

        lifecycleScope.launch {
            try {
                if (isSubscribed) {
                    subscribedUserDocRef.set(mapOf("subscribed_at" to FieldValue.serverTimestamp()))
                        .await()
                } else {
                    subscribedUserDocRef.delete().await()
                }
            } catch (e: Exception) {
                Log.e("update", "updateSubscription: ${e.message}")
                Toast.makeText(requireContext(), "Failed to update subscription: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
