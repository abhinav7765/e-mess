package com.abhinav.shivshakti

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.abhinav.shivshakti.AdminDashboardFragment.Companion.ARG_LOCATION_ID
import com.abhinav.shivshakti.databinding.FragmentAdminPaymentBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FirebaseFirestore

class AdminPaymentFragment : Fragment(), UserAdapter.OnItemClickListener {

    private var _binding: FragmentAdminPaymentBinding? = null
    private val binding get() = _binding!!

    private lateinit var db: FirebaseFirestore
    private var allUsers = listOf<User>()
    private lateinit var userAdapter: UserAdapter
    private lateinit var sessionManager: SessionManager
    private var locationId: String? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(requireContext())
        arguments?.let {
            locationId = it.getString(ARG_LOCATION_ID)
        }
        if (locationId.isNullOrBlank()) {
            locationId = sessionManager.getLocationId()
        }
    }
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminPaymentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = FirebaseFirestore.getInstance()

        setupRecyclerView()
        fetchUsers()
    }

    private fun setupRecyclerView() {
        userAdapter = UserAdapter(ArrayList(), this)
        binding.recyclerView.layoutManager = LinearLayoutManager(context)
        binding.recyclerView.adapter = userAdapter
    }

    private fun fetchUsers() {
        binding.progressBar.visibility = View.VISIBLE
        if (locationId.isNullOrBlank()) {
            binding.progressBar.visibility = View.GONE
            Log.e("AdminPaymentFragment", "Location ID not found in session.")
            updateNoUsersMessage()
            return
        }

        db.collection("locations").document(locationId!!).collection("users")
            .whereNotEqualTo("role", "Admin")
            .get()
            .addOnSuccessListener { result ->
                if (result != null && !result.isEmpty) {
                    allUsers = result.documents.map { document ->
                        User(
                            name = document.getString("name") ?: "",
                            email = document.getString("email") ?: "",
                            uid = document.id,
                            batch = document.getString("batch") ?: ""
                        )
                    }
                    setupBatchFilter()
                    filterUsersByBatch("All")
                }
                binding.progressBar.visibility = View.GONE
                updateNoUsersMessage()
            }
            .addOnFailureListener { exception ->
                binding.progressBar.visibility = View.GONE
                Log.e("AdminPaymentFragment", "Error fetching users", exception)
                updateNoUsersMessage()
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
        userAdapter.updateList(filteredList)
        updateNoUsersMessage()
    }

    private fun updateNoUsersMessage() {
        if (userAdapter.itemCount == 0) {
            binding.tvNoUsers.visibility = View.VISIBLE
            binding.recyclerView.visibility = View.GONE
        } else {
            binding.tvNoUsers.visibility = View.GONE
            binding.recyclerView.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onItemClick(position: Int) {
        val user = (binding.recyclerView.adapter as UserAdapter).userList[position]
        val action =
            AdminPaymentFragmentDirections.actionAdminPaymentFragmentToAdminAddPaymentFragment(user.uid, locationId!!)
        findNavController().navigate(action)
    }
}
