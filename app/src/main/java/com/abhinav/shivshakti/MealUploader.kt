package com.abhinav.shivshakti

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MealUploader(
    private val context: Context,
    private val firestore: FirebaseFirestore,
    private val listener: UploadListener
) {

    interface UploadListener {
        fun onUploadProgress(message: String)
        fun onUploadComplete(message: String)
        fun onUploadError(message: String)
    }

    suspend fun uploadImages(
        uris: List<Uri>,
        label: String,
        mealTime: String,
        locationId: String,
    ) {
        withContext(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) { listener.onUploadProgress("Uploading images...") }
                val imageUrls = uris.map { uri ->
                    async(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                            ?: throw Exception("Failed to read image file.")
                        uploadToImageKit(bytes)
                    }
                }.awaitAll()

                withContext(Dispatchers.Main) { listener.onUploadProgress("Saving meal details...") }
                saveMealToFirestore(label, imageUrls, mealTime, locationId)

                withContext(Dispatchers.Main) { listener.onUploadComplete("Meal uploaded successfully!") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { listener.onUploadError("Upload failed: ${e.message}") }
            }
        }
    }

    private suspend fun uploadToImageKit(bytes: ByteArray): String {
        val fileName = "img_${System.currentTimeMillis()}.jpg"
        val privateKey = "private_ZO5ybPBCy4KVp51hG7TKBMNr2Ew=" // This should be stored securely
        val credential = Base64.encodeToString("$privateKey:".toByteArray(), Base64.NO_WRAP)

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, bytes.toRequestBody("image/*".toMediaTypeOrNull()))
            .addFormDataPart("fileName", fileName)
            .build()

        val request = Request.Builder()
            .url("https://upload.imagekit.io/api/v1/files/upload")
            .addHeader("Authorization", "Basic $credential")
            .post(requestBody)
            .build()

        val response = OkHttpClient().newCall(request).execute()
        val result = response.body?.string()

        if (!response.isSuccessful || result == null) throw Exception("ImageKit error: $result")

        return Regex("\"url\":\"(.*?)\"").find(result)?.groupValues?.get(1)?.replace("\\/", "/")
            ?: throw Exception("URL not found in ImageKit response")
    }

    private suspend fun saveMealToFirestore(name: String, imageUrls: List<String>, mealTime: String, locationId: String) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val docId = "${today}_${mealTime}"
        val docRef = firestore.collection("locations").document(locationId).collection("food_pics")
            .document(docId)

        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            if (snapshot.exists()) {
                transaction.update(
                    docRef,
                    "imageUrls",
                    FieldValue.arrayUnion(*imageUrls.toTypedArray())
                )
            } else {
                val foodItem = FoodItem(name, imageUrls, mealTime, today)
                transaction.set(docRef, foodItem)
            }
            null
        }.await()
    }
}
