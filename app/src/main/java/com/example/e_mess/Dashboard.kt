package com.example.e_mess

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.e_mess.databinding.DashboardBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Dashboard : Fragment() {

    private var _binding: DashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var foodMenuAdapter: FoodMenuAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        setupRecyclerView()
        fetchUserData()
        fetchTodaysMenu()
    }

    private fun setupRecyclerView() {
        foodMenuAdapter = FoodMenuAdapter(emptyList())
        binding.foodView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = foodMenuAdapter
        }
    }

    private fun fetchUserData() {
        val currentUser = auth.currentUser ?: return
        firestore.collection("users").document(currentUser.uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    populateMessCard(document)
                }
            }
    }

    private fun fetchTodaysMenu() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        firestore.collection("food_pics").whereEqualTo("date", today).get()
            .addOnSuccessListener { documents ->
                val foodItems = documents.toObjects(FoodItem::class.java)
                foodMenuAdapter.updateData(foodItems)
            }
    }

    private fun populateMessCard(userDoc: DocumentSnapshot) {
        binding.nameTextView.text = userDoc.getString("name") ?: "N/A"
        binding.batchTextView.text = "${userDoc.getString("batch") ?: "N/A"} Batch"

        val isHosteller = userDoc.getBoolean("isHosteller") ?: false
        binding.roomTextView.text = if (isHosteller) "Room: ${userDoc.getLong("roomNo") ?: "N/A"}" else "Non-Hosteller"

        binding.messLocationTextView.text = userDoc.getString("messLocation") ?: "N/A"
        binding.tvWelcome.text = "Welcome, ${userDoc.getString("name")?.split(" ")?.get(0) ?: "User"}!"

        // Set default launcher icon for the photo
        binding.photoImageView.setImageResource(R.mipmap.ic_launcher)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
