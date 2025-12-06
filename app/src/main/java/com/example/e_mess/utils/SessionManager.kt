package com.example.e_mess.utils

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("user_session", Context.MODE_PRIVATE)

    fun saveLogin(username: String) {
        val editor = prefs.edit()
        editor.putBoolean("isLoggedIn", true)
        editor.putString("username", username)
        editor.apply()
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean("isLoggedIn", false)
    }

    fun getUsername(): String? {
        return prefs.getString("username", null)
    }
    fun clearSession() {
        prefs.edit().clear().apply()
    }


    fun logout() {
        val editor = prefs.edit()
        editor.clear()
        editor.apply()
    }
}
