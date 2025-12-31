package com.abhinav.shivshakti

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.abhinav.shivshakti.databinding.SignUpBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.abhinav.shivshakti.R

class SignUp : Fragment() {

    private lateinit var binding: SignUpBinding
    private val batchList = listOf("2022", "2023", "2024", "2025", "2026", "2027")
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = SignUpBinding.inflate(inflater, container, false)
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupDropdowns()
        setupLiveValidation()
        binding.btnSignUp.setOnClickListener { validateAndSignup() }

        binding.rgHosteller.setOnCheckedChangeListener { _, checkedId ->
            binding.roomLayout.isVisible = checkedId == R.id.rbHostellerYes
        }
    }


    private fun setupDropdowns() {
        val batchAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, batchList)
        binding.etBatch.setAdapter(batchAdapter)

        val messLocationAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            AppConstants.messLocationList
        )
        binding.etMessLocation.setAdapter(messLocationAdapter)
    }


    // 🔥 FIREBASE SIGNUP (email = username)
    private fun validateAndSignup() {

        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        val confirmPassword = binding.etConfirmPassword.text.toString().trim()
        val name = binding.etName.text.toString().trim()
        val mobNo = binding.etMobNo.text.toString().trim()
        val batch = binding.etBatch.text.toString().trim()
        val messLocation = binding.etMessLocation.text.toString().trim()
        val roomNo = binding.etRoomNo.text.toString().trim()
        val isHosteller = binding.rgHosteller.checkedRadioButtonId == R.id.rbHostellerYes

        if (email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty() ||
            name.isEmpty() || mobNo.isEmpty() || batch.isEmpty() || messLocation.isEmpty()
        ) {
            Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (isHosteller && roomNo.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter room number", Toast.LENGTH_SHORT).show()
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Please enter a valid email"
            return
        }

        if (name.length > 30) {
            binding.etName.error = "Name must be less than 30 characters"
            return
        }

        if (password.length > 12) {
            binding.etPassword.error = "Password must be less than 12 characters"
            return
        }

        if (password != confirmPassword) {
            binding.etConfirmPassword.error = "Passwords do not match"
            return
        }

        if (!mobNo.matches(Regex("^[0-9]{10}$"))) {
            binding.etMobNo.error = "Enter a valid 10-digit mobile number"
            return
        }

        if (isHosteller && !roomNo.matches(Regex("^[0-9]{1,3}$"))) {
            binding.etRoomNo.error = "Room number must be up to 3 digits"
            return
        }

        if (!batchList.contains(batch)) {
            binding.etBatch.error = "Select a valid batch"
            return
        }

        if (!AppConstants.messLocationList.contains(messLocation)) {
            binding.etMessLocation.error = "Select a valid mess location"
            return
        }

        if (binding.rgHosteller.checkedRadioButtonId == -1) {
            Toast.makeText(
                requireContext(),
                "Please select Hosteller or Day Scholar",
                Toast.LENGTH_SHORT
            ).show()
            return
        }


        // 🔥 FIREBASE AUTH CREATE USER
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->

                val uid = result.user?.uid ?: return@addOnSuccessListener
                val locationId = AppConstants.messLocationMap[messLocation]

                if (locationId == null) {
                    Toast.makeText(
                        requireContext(),
                        "Invalid mess location selected",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addOnSuccessListener
                }

                // 🔥 Create Firestore user document
                val userMap: HashMap<String, Any> = hashMapOf(
                    "email" to email,
                    "name" to name,
                    "mobNo" to mobNo,
                    "batch" to batch,
                    "messLocation" to messLocation,
                    "isHosteller" to isHosteller,
                    "role" to "User" // default role for new signups
                )

                if (isHosteller) {
                    userMap["roomNo"] = roomNo.toInt()
                }

                firestore.collection("locations").document(locationId).collection("users")
                    .document(uid)
                    .set(userMap)
                    .addOnSuccessListener { 
                        Toast.makeText(
                            requireContext(),
                            "User registered successfully!",
                            Toast.LENGTH_LONG
                        ).show()

                        findNavController().navigate(
                            R.id.action_SignUp_to_LoginFragment,
                        )
                    }
                    .addOnFailureListener {
                        Toast.makeText(
                            requireContext(),
                            "Failed to save user data",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .addOnFailureListener { 
                Toast.makeText(requireContext(), "Signup Failed: ${it.message}", Toast.LENGTH_SHORT)
                    .show()
            }
    }


    private fun setupLiveValidation() {

        binding.etEmail.addTextChangedListener { 
            val email = it.toString().trim()
            binding.etEmail.error = 
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    "Invalid email format"
                } else null
        }

        binding.etName.addTextChangedListener { 
            binding.etName.error = if (it.toString().length > 30) "Max 30 chars" else null
        }

        binding.etPassword.addTextChangedListener { 
            binding.etPassword.error = if (it.toString().length > 12) "Max 12 chars" else null
        }

        binding.etConfirmPassword.addTextChangedListener { 
            binding.etConfirmPassword.error = 
                if (it.toString() != binding.etPassword.text.toString()) "Passwords don't match"
                else null
        }

        binding.etMobNo.addTextChangedListener { 
            binding.etMobNo.error = 
                if (!it.toString().matches(Regex("^[0-9]{10}$"))) "Enter valid mobile"
                else null
        }

        binding.etRoomNo.addTextChangedListener { 
            binding.etRoomNo.error = 
                if (!it.toString().matches(Regex("^[0-9]{1,3}$"))) "Max 3 digits"
                else null
        }

        binding.etBatch.setOnFocusChangeListener { _, f ->
            if (!f && !batchList.contains(binding.etBatch.text.toString()))
                binding.etBatch.error = "Select valid batch"
        }

        binding.etMessLocation.setOnFocusChangeListener { _, f ->
            if (!f && !AppConstants.messLocationList.contains(binding.etMessLocation.text.toString()))
                binding.etMessLocation.error = "Select valid mess location"
        }
    }
}
