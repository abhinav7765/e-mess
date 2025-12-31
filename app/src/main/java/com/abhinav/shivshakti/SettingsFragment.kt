package com.abhinav.shivshakti

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.abhinav.shivshakti.databinding.FragmentSettingBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        sessionManager = SessionManager(requireContext())

        binding.btnUpdateMyProfile.setOnClickListener {
            findNavController().navigate(R.id.action_settingsFragment_to_updateMyProfileFragment)
        }

        binding.btnForgotPassword.setOnClickListener {
            val email = auth.currentUser?.email
            if (email != null) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Reset Password")
                    .setMessage("Are you sure you want to send a password reset email to $email?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Send") { _, _ ->
                        auth.sendPasswordResetEmail(email)
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    Toast.makeText(
                                        requireContext(),
                                        "Password reset email sent to $email",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        requireContext(),
                                        "Failed to send password reset email.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                    }
                    .show()
            }
        }

        binding.btnLogout.setOnClickListener {
            logoutUser()
        }
    }

    private fun logoutUser() {
        // Sign out from Firebase
        auth.signOut()
        // Clear local session data
        sessionManager.logout()

        // Restart the app by navigating to the MainActivity
        val intent = Intent(requireActivity(), MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
