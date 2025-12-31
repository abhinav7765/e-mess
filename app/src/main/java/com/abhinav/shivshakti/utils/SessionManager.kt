package com.abhinav.shivshakti.utils

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("user_session", Context.MODE_PRIVATE)

    companion object {
        private const val IS_LOGGED_IN = "isLoggedIn"
        private const val KEY_USERNAME = "username"
        private const val KEY_USER_ROLE = "userRole"
        private const val KEY_LOCATION_ID = "locationId"
        private const val KEY_USER_NAME = "userName"
        private const val KEY_MOB_NO = "mobNo"
        private const val KEY_BATCH = "batch"
        private const val KEY_IS_HOSTELLER = "isHosteller"
        private const val KEY_ROOM_NO = "roomNo"
    }

    fun saveLogin(
        username: String, userRole: String, locationId: String, name: String, mobNo: String,
        batch: String? = null, isHosteller: Boolean? = null, roomNo: String? = null
    ) {
        val editor = prefs.edit()
        editor.putBoolean(IS_LOGGED_IN, true)
        editor.putString(KEY_USERNAME, username)
        editor.putString(KEY_USER_ROLE, userRole)
        editor.putString(KEY_LOCATION_ID, locationId)
        editor.putString(KEY_USER_NAME, name)
        editor.putString(KEY_MOB_NO, mobNo)
        batch?.let { editor.putString(KEY_BATCH, it) }
        isHosteller?.let { editor.putBoolean(KEY_IS_HOSTELLER, it) }
        roomNo?.let { editor.putString(KEY_ROOM_NO, it) }
        editor.apply()
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean(IS_LOGGED_IN, false)
    }

    fun getUsername(): String? {
        return prefs.getString(KEY_USERNAME, null)
    }

    fun getUserRole(): String? {
        return prefs.getString(KEY_USER_ROLE, null)
    }

    fun getLocationId(): String? {
        return prefs.getString(KEY_LOCATION_ID, null)
    }

    fun getUserName(): String? {
        return prefs.getString(KEY_USER_NAME, null)
    }

    fun getMobNo(): String? {
        return prefs.getString(KEY_MOB_NO, null)
    }

    fun getBatch(): String? {
        return prefs.getString(KEY_BATCH, null)
    }

    fun getIsHosteller(): Boolean {
        return prefs.getBoolean(KEY_IS_HOSTELLER, false)
    }

    fun getRoomNo(): String? {
        return prefs.getString(KEY_ROOM_NO, null)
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
