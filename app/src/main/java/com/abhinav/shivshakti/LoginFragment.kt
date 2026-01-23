package com.abhinav.shivshakti

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.abhinav.shivshakti.databinding.LoginPageBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginFragment : Fragment() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private var _binding: LoginPageBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(requireContext())
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // Check session before the view is created
        if (sessionManager.isLoggedIn()) {
            navigateToDashboard(sessionManager.getUserRole())
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LoginPageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupDropdown()

        binding.userTypeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId == R.id.user_radio_button) {
                binding.messLocationLayout.visibility = View.VISIBLE
            } else {
                binding.messLocationLayout.visibility = View.GONE
            }
        }

        binding.loginBtn.setOnClickListener {
            val email = binding.email.text.toString().trim()
            val password = binding.password.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Snackbar.make(view, "Please enter email and password", Snackbar.LENGTH_LONG).show()
                return@setOnClickListener
            }
            loginUser(email, password)
        }

        binding.signBtn.setOnClickListener {
            findNavController().navigate(R.id.action_LoginFragment_to_SignUp)
        }

        binding.forgotPasswordText.setOnClickListener {
            showForgotPasswordDialog()
        }
    }

    private fun setupDropdown() {
        val messLocationAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            AppConstants.messLocationList
        )
        binding.etMessLocation.setAdapter(messLocationAdapter)
    }

    private fun showForgotPasswordDialog() {
        val builder = AlertDialog.Builder(requireContext())
        builder.setTitle("Forgot Password")
        val view = layoutInflater.inflate(R.layout.dialog_forgot_password, null)
        val emailEditText = view.findViewById<EditText>(R.id.et_email)
        builder.setView(view)
        builder.setPositiveButton("Reset") { _, _ ->
            val email = emailEditText.text.toString().trim()
            if (email.isNotEmpty()) {
                sendPasswordResetEmail(email)
            } else {
                Snackbar.make(requireView(), "Please enter your email", Snackbar.LENGTH_LONG).show()
            }
        }
        builder.setNegativeButton("Cancel") { _, _ -> }.create().show()
    }

    private fun sendPasswordResetEmail(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                if (_binding == null) return@addOnSuccessListener
                Snackbar.make(requireView(), "Password reset email sent", Snackbar.LENGTH_LONG)
                    .show()
            }
            .addOnFailureListener {
                if (_binding == null) return@addOnFailureListener
                Snackbar.make(
                    requireView(),
                    "Failed to send password reset email",
                    Snackbar.LENGTH_LONG
                ).show()
            }
    }

    private fun loginUser(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                if (_binding == null) return@addOnSuccessListener
                val firebaseUser = result.user
                if (firebaseUser != null) {
                    checkUserRole(firebaseUser.uid, email)
                }
            }
            .addOnFailureListener {
                if (_binding == null) return@addOnFailureListener
                Snackbar.make(requireView(), "Invalid email or password", Snackbar.LENGTH_LONG)
                    .show()
            }
    }

    private fun checkUserRole(uid: String, email: String) {
        if (_binding == null) return
        if (binding.adminRadioButton.isChecked) {
            firestore.collection("admins").document(uid).get()
                .addOnSuccessListener { document ->
                    if (_binding == null) return@addOnSuccessListener
                    if (document != null && document.exists()) {
                        val role = document.getString("role") ?: ""
                        val name = document.getString("name") ?: ""
                        val locationId = document.getString("locationId") ?: ""
                        val mobNo = document.getString("mobNo") ?: ""

                        sessionManager.saveLogin(email, role, locationId, name, mobNo)
                        navigateToDashboard(role)
                    } else {
                        Snackbar.make(requireView(), "You are not an admin.", Snackbar.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { 
                     if (_binding == null) return@addOnFailureListener
                     Snackbar.make(requireView(), "Error checking user data.", Snackbar.LENGTH_LONG).show()
                }
        } else {
            val messLocation = binding.etMessLocation.text.toString().trim()
            if (messLocation.isEmpty()) {
                Snackbar.make(requireView(), "Please select a mess location", Snackbar.LENGTH_LONG).show()
                return
            }
            val locationId = AppConstants.messLocationMap[messLocation]
            if (locationId == null) {
                Snackbar.make(requireView(), "Please select a valid mess location", Snackbar.LENGTH_LONG).show()
                return
            }
            checkRegularUser(uid, email, locationId)
        }
    }

    private fun checkRegularUser(uid: String, email: String, locationId: String) {
        firestore.collection("locations").document(locationId).collection("users").document(uid)
            .get()
            .addOnSuccessListener { document ->
                if (_binding == null) return@addOnSuccessListener
                if (document != null && document.exists()) {
                    val role = document.getString("role") ?: "User"
                    val name = document.getString("name") ?: ""
                    val mobNo = document.getString("mobNo") ?: ""
                    val batch = document.getString("batch") ?: ""
                    val isHosteller = document.getBoolean("isHosteller") ?: false
                    val roomNo = document.getLong("roomNo")?.toString() ?: ""

                    sessionManager.saveLogin(email, role, locationId, name, mobNo, batch, isHosteller, roomNo)
                    navigateToDashboard(role)
                } else {
                    Snackbar.make(
                        requireView(),
                        "User not registered in this mess location.",
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            }
            .addOnFailureListener {
                if (_binding == null) return@addOnFailureListener
                Snackbar.make(requireView(), "Error checking user data.", Snackbar.LENGTH_LONG)
                    .show()
            }
    }

    private fun navigateToDashboard(role: String?) {
        when (role) {
            "Admin", "SuperAdmin" -> {
                val intent = Intent(requireActivity(), AdminActivity::class.java)
                startActivity(intent)
                requireActivity().finish()
            }
            else -> {
                val navOptions = NavOptions.Builder()
                    .setPopUpTo(R.id.LoginFragment, true)
                    .build()
                findNavController().navigate(
                    R.id.action_LoginFragment_to_Dashboard,
                    null,
                    navOptions
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
