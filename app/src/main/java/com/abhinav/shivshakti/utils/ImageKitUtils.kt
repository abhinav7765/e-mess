package com.abhinav.shivshakti.utils

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ImageKitUtils {

    private val client = OkHttpClient()
    private const val privateKey = "private_ZO5ybPBCy4KVp51hG7TKBMNr2Ew=" // Replace with your key

    suspend fun deleteOldFiles() = withContext(Dispatchers.IO) {
        try {
            val filesToDelete = getOldFiles()
            if (filesToDelete.isNotEmpty()) {
                deleteFiles(filesToDelete)
            }
        } catch (e: Exception) {
            Log.e("ImageKitUtils", "Error deleting old files", e)
        }
    }

    private fun getOldFiles(): List<String> {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -7)
        val sevenDaysAgo = calendar.time
        val oldFiles = mutableListOf<String>()

        val request = Request.Builder()
            .url("https://api.imagekit.io/v1/files?limit=1000") // Adjust limit as needed
            .get()
            .addHeader("Authorization", "Basic ${Base64.encodeToString("$privateKey:".toByteArray(), Base64.NO_WRAP)}")
            .build()

        val response = client.newCall(request).execute()
        if (response.isSuccessful) {
            val responseData = response.body?.string()
            val jsonObject = responseData?.let { JSONObject(it) }

            if (jsonObject != null) {
                val jsonArray = jsonObject.optJSONArray("items")
                if (jsonArray != null) {
                    val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                    for (i in 0 until jsonArray.length()) {
                        val fileObject = jsonArray.getJSONObject(i)
                        val createdAtStr = fileObject.getString("createdAt")
                        try {
                            val createdAt = dateFormat.parse(createdAtStr)
                            if (createdAt != null && createdAt.before(sevenDaysAgo)) {
                                oldFiles.add(fileObject.getString("fileId"))
                            }
                        } catch (e: java.text.ParseException) {
                            Log.e("ImageKitUtils", "Could not parse date: $createdAtStr", e)
                        }
                    }
                }
            }
        }
        return oldFiles
    }

    private fun deleteFiles(fileIds: List<String>) {
        val json = JSONObject()
        json.put("fileIds", fileIds)

        val body = json.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("https://api.imagekit.io/v1/files/batch/deleteByFileIds")
            .post(body)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Basic ${Base64.encodeToString("$privateKey:".toByteArray(), Base64.NO_WRAP)}")
            .build()

        client.newCall(request).execute()
    }
}
