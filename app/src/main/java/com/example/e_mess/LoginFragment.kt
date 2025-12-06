package com.example.e_mess

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.e_mess.databinding.LoginPageBinding
import com.example.e_mess.utils.SessionManager
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginFragment : Fragment() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private var _binding: LoginPageBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LoginPageBinding.inflate(inflater, container, false)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        sessionManager = SessionManager(requireContext())

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (auth.currentUser != null) {
            checkUserRole(auth.currentUser!!.uid)
            return
        }

        binding.loginBtn.setOnClickListener {
            val email = binding.email.text.toString().trim()
            val password = binding.password.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Snackbar.make(view, "Please enter all fields", Snackbar.LENGTH_LONG).show()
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
        builder.setNegativeButton("Cancel") { _, _ -> }
        builder.create().show()
    }

    private fun sendPasswordResetEmail(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                Snackbar.make(requireView(), "Password reset email sent", Snackbar.LENGTH_LONG).show()
            }
            .addOnFailureListener {
                Snackbar.make(requireView(), "Failed to send password reset email", Snackbar.LENGTH_LONG).show()
            }
    }

    private fun loginUser(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val firebaseUser = result.user
                if (firebaseUser != null) {
                    checkUserRole(firebaseUser.uid)
                }
            }
            .addOnFailureListener {
                Snackbar.make(requireView(), "Invalid email or password", Snackbar.LENGTH_LONG).show()
            }
    }

    private fun checkUserRole(uid: String) {
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                val role = document?.getString("role")

                if (role == "Admin") {
                    // Navigate to AdminActivity and finish the current activity
                    val intent = Intent(requireActivity(), AdminActivity::class.java)
                    startActivity(intent)
                    requireActivity().finish()
                } else {
                    // Navigate to the student dashboard within the current nav graph
                    val navOptions = NavOptions.Builder()
                        .setPopUpTo(R.id.LoginFragment, true)
                        .build()
                    findNavController().navigate(R.id.action_LoginFragment_to_Dashboard, null, navOptions)
                }
            }
            .addOnFailureListener {
                // Default to MainActivity if role check fails, but navigate properly
                val navOptions = NavOptions.Builder()
                    .setPopUpTo(R.id.LoginFragment, true)
                    .build()
                findNavController().navigate(R.id.action_LoginFragment_to_Dashboard, null, navOptions)
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
