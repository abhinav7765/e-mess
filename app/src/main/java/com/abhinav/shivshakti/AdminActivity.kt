package com.abhinav.shivshakti

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.abhinav.shivshakti.databinding.ActivityAdminBinding
import com.abhinav.shivshakti.utils.SessionManager

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private lateinit var navController: NavController
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)
        sessionManager = SessionManager(this)

        if (sessionManager.getUserRole() == "SuperAdmin") {
            val username = sessionManager.getUsername() ?: ""
            val userRole = sessionManager.getUserRole() ?: ""
            val name = sessionManager.getUserName() ?: ""
            val mobNo = sessionManager.getMobNo() ?: ""
            sessionManager.saveLogin(username, userRole, "GEC_MADHUBANI", name, mobNo)
        }

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment_admin) as NavHostFragment
        navController = navHostFragment.navController

        val navGraph = navController.navInflater.inflate(R.navigation.admin_nav_graph)
        navController.graph = navGraph

        binding.bottomNavAdmin.setupWithNavController(navController)

        binding.bottomNavAdmin.setOnItemReselectedListener {
            // Do nothing to prevent recreation of the fragment and crash
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.adminUpdateProfileFragment -> {
                    binding.bottomNavAdmin.visibility = View.GONE
                }
                else -> {
                    binding.bottomNavAdmin.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp() || super.onSupportNavigateUp()
    }
}
