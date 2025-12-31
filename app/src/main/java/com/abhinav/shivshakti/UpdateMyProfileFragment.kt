package com.abhinav.shivshakti

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.abhinav.shivshakti.databinding.FragmentUpdateMyProfileBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class UpdateMyProfileFragment : Fragment() {

    private lateinit var binding: FragmentUpdateMyProfileBinding
    private val batchList = listOf("2022", "2023", "2024", "2025", "2026", "2027")

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentUpdateMyProfileBinding.inflate(inflater, container, false)
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupDropdowns()
        loadProfileData()

        binding.btnUpdateProfile.setOnClickListener { validateAndUpdateProfile() }

        binding.rgHosteller.setOnCheckedChangeListener { _, checkedId ->
            binding.roomLayout.isVisible = checkedId == R.id.rbHostellerYes
        }
    }

    private fun setupDropdowns() {
        val batchAdapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, batchList)
        binding.etBatch.setAdapter(batchAdapter)
    }

    private fun loadProfileData() {
        // Pre-fill data from session for instant UI
        binding.etEmail.setText(sessionManager.getUsername())
        binding.etName.setText(sessionManager.getUserName())
        binding.etMobNo.setText(sessionManager.getMobNo())
        binding.etBatch.setText(sessionManager.getBatch(), false)
        binding.etMessLocation.setText(sessionManager.getLocationId())

        if (sessionManager.getIsHosteller()) {
            binding.rgHosteller.check(R.id.rbHostellerYes)
            binding.etRoomNo.setText(sessionManager.getRoomNo())
        } else {
            binding.rgHosteller.check(R.id.rbHostellerNo)
        }
    }

    private fun validateAndUpdateProfile() {
        val name = binding.etName.text.toString().trim()
        val mobNo = binding.etMobNo.text.toString().trim()
        val batch = binding.etBatch.text.toString().trim()
        val roomNo = binding.etRoomNo.text.toString().trim()
        val isHosteller = binding.rgHosteller.checkedRadioButtonId == R.id.rbHostellerYes

        if (name.isEmpty() || mobNo.isEmpty() || batch.isEmpty()) {
            Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (isHosteller && roomNo.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter room number", Toast.LENGTH_SHORT).show()
            return
        }

        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()

        val userMap: HashMap<String, Any> = hashMapOf(
            "name" to name,
            "mobNo" to mobNo,
            "batch" to batch,
            "isHosteller" to isHosteller
        )

        if (isHosteller) {
            userMap["roomNo"] = roomNo.toInt()
        }

        if (!locationId.isNullOrBlank()) {
            firestore.collection("locations").document(locationId).collection("users")
                .document(userId)
                .update(userMap)
                .addOnSuccessListener {
                    sessionManager.saveLogin(
                        sessionManager.getUsername()!!,
                        sessionManager.getUserRole()!!,
                        locationId,
                        name,
                        mobNo,
                        batch,
                        isHosteller,
                        roomNo
                    )
                    Toast.makeText(
                        requireContext(),
                        "Profile updated successfully!",
                        Toast.LENGTH_SHORT
                    ).show()
                    findNavController().popBackStack()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(
                        requireContext(),
                        "Failed to update profile: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        } else {
            Toast.makeText(requireContext(), "User location not found. Cannot update profile.", Toast.LENGTH_LONG).show()
        }
    }
}
