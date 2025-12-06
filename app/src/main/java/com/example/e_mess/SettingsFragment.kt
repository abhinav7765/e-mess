package com.example.e_mess

import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.e_mess.databinding.FragmentSettingBinding
import com.example.e_mess.utils.SessionManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var sessionManager: SessionManager

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bytes = requireContext().contentResolver.openInputStream(uri)?.readBytes()
            if (bytes != null) {
                uploadImageToImageKit(bytes)
            }
        }
    }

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

        binding.btnUploadPicture.text = "Pick & Upload Image"

        binding.btnUploadPicture.setOnClickListener {
            imagePicker.launch("image/*")
        }

        binding.btnLogout.setOnClickListener {
            logoutUser()
        }
    }

    private fun logoutUser() {
        // Sign out from Firebase
        auth.signOut()
        // Clear local session data
        sessionManager.clearSession()
        
        // Navigate back to the login screen
        findNavController().navigate(R.id.action_settingsFragment_to_LoginFragment)
        Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
    }

    private fun uploadImageToImageKit(bytes: ByteArray) {
        lifecycleScope.launch {
            try {
                val uploadedUrl = uploadToImageKit(bytes)

                binding.userInfoText.text = "Uploaded URL:\n$uploadedUrl"

                Glide.with(this@SettingsFragment)
                    .load(uploadedUrl)
                    .into(binding.profileImageView)

            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------------------
    //  ImageKit Upload Function
    // ---------------------------
    private suspend fun uploadToImageKit(bytes: ByteArray): String =
        withContext(Dispatchers.IO) {

            val fileName = "img_${System.currentTimeMillis()}.jpg"

            // Replace with your private API key
            val privateKey = "private_ZO5ybPBCy4KVp51hG7TKBMNr2Ew="
            val credential = Base64.encodeToString("$privateKey:".toByteArray(), Base64.NO_WRAP)

            val client = OkHttpClient()

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    fileName,
                    RequestBody.create("image/*".toMediaTypeOrNull(), bytes)
                )
                .addFormDataPart("fileName", fileName)
                .build()

            val request = Request.Builder()
                .url("https://upload.imagekit.io/api/v1/files/upload")
                .addHeader("Authorization", "Basic $credential")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val result = response.body?.string()

            if (!response.isSuccessful || result == null) {
                throw Exception("ImageKit error: $result")
            }

            // Extract the URL from JSON
            val url = Regex("\"url\":\"(.*?)\"")
                .find(result)
                ?.groupValues?.get(1)
                ?.replace("\\/", "/")

            url ?: throw Exception("URL not found in ImageKit response")
        }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
