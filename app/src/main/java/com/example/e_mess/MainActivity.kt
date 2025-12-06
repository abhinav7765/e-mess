package com.example.e_mess

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupWithNavController
import com.example.e_mess.databinding.ActivityMainBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment_content_main) as NavHostFragment
        navController = navHostFragment.navController

        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.Dashboard, R.id.attendanceFragment, R.id.buyFragment, R.id.settingsFragment)
        )

        binding.bottomNavigationView.setupWithNavController(navController)

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.LoginFragment, R.id.SignUp -> {
                    binding.bottomNavigationView.visibility = View.GONE
                    binding.fabFeedback.visibility = View.GONE
                }
                R.id.Dashboard -> {
                    binding.bottomNavigationView.visibility = View.VISIBLE
                    binding.fabFeedback.visibility = View.VISIBLE
                }
                else -> {
                    binding.bottomNavigationView.visibility = View.VISIBLE
                    binding.fabFeedback.visibility = View.GONE
                }
            }
        }

        binding.fabFeedback.setOnClickListener {
            showFeedbackDialog()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentDest = navController.currentDestination?.id
                if (currentDest == R.id.Dashboard) {
                    finish()
                } else if (currentDest == R.id.LoginFragment || currentDest == R.id.SignUp) {
                    finish()
                } else {
                    navController.navigateUp(appBarConfiguration)
                }
            }
        })
    }

    private fun showFeedbackDialog() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            Toast.makeText(this, "You must be logged in to submit feedback.", Toast.LENGTH_SHORT).show()
            return
        }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Submit Feedback")

        val input = EditText(this)
        input.hint = "Enter your feedback here"
        builder.setView(input)

        builder.setPositiveButton("Submit") { _, _ ->
            val feedbackText = input.text.toString().trim()
            if (feedbackText.isNotEmpty()) {
                firestore.collection("users").document(currentUser.uid).get().addOnSuccessListener { userDoc ->
                    val userName = userDoc.getString("name") ?: "Anonymous"
                    val feedbackData = hashMapOf(
                        "feedback" to feedbackText,
                        "user_id" to currentUser.uid,
                        "user_name" to userName,
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                    firestore.collection("user_feedback").add(feedbackData)
                        .addOnSuccessListener { Toast.makeText(this, "Feedback submitted!", Toast.LENGTH_SHORT).show() }
                        .addOnFailureListener { Toast.makeText(this, "Failed to submit feedback.", Toast.LENGTH_SHORT).show() }
                }
            }
        }
        builder.setNegativeButton("Cancel", null)
        builder.show()
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
}
