package com.abhinav.shivshakti

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.abhinav.shivshakti.databinding.FragmentAdminUpdateProfileBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AdminUpdateProfileFragment : Fragment() {

    private lateinit var binding: FragmentAdminUpdateProfileBinding

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAdminUpdateProfileBinding.inflate(inflater, container, false)
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadProfileData()

        binding.btnUpdateProfile.setOnClickListener { validateAndUpdateProfile() }
    }

    private fun loadProfileData() {
        binding.etEmail.setText(sessionManager.getUsername())
        binding.etRole.setText(sessionManager.getUserRole())
        binding.etName.setText(sessionManager.getUserName())
        binding.etMobNo.setText(sessionManager.getMobNo())

        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()
        val userRole = sessionManager.getUserRole()

        if (userRole != "super_admin" && locationId.isNullOrBlank()) {
            Toast.makeText(requireContext(), "User location not found. Cannot load profile.", Toast.LENGTH_LONG).show()
            return
        }

        val userDocRef = if (userRole == "super_admin") {
            firestore.collection("users").document(userId)
        } else {
            firestore.collection("locations").document(locationId!!).collection("users").document(userId)
        }

        userDocRef.get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    binding.etName.setText(document.getString("name"))
                    binding.etMobNo.setText(document.getString("mobNo"))
                }
            }
            .addOnFailureListener { 
                Toast.makeText(requireContext(), "Failed to load profile.", Toast.LENGTH_SHORT).show()
                findNavController().popBackStack()
            }
    }

    private fun validateAndUpdateProfile() {
        val name = binding.etName.text.toString().trim()
        val mobNo = binding.etMobNo.text.toString().trim()

        if (name.isEmpty() || mobNo.isEmpty()) {
            Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        val userId = auth.currentUser?.uid ?: return
        val locationId = sessionManager.getLocationId()
        val userRole = sessionManager.getUserRole()

        if (userRole != "super_admin" && locationId.isNullOrBlank()) {
            Toast.makeText(requireContext(), "User location not found. Cannot update profile.", Toast.LENGTH_LONG).show()
            return
        }

        val userMap: HashMap<String, Any> = hashMapOf(
            "name" to name,
            "mobNo" to mobNo
        )

        val userDocRef = if (userRole == "super_admin") {
            firestore.collection("users").document(userId)
        } else {
            firestore.collection("locations").document(locationId!!).collection("users").document(userId)
        }

        userDocRef.update(userMap)
            .addOnSuccessListener {
                sessionManager.saveLogin(
                    sessionManager.getUsername()!!,
                    sessionManager.getUserRole()!!,
                    locationId ?: "",
                    name,
                    mobNo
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
    }
}
