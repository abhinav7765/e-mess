package com.example.e_mess

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.e_mess.databinding.DialogUploadMealBinding
import com.example.e_mess.databinding.FragmentAdminDashboardBinding
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var foodMenuAdapter: FoodMenuAdapter
    private var latestTmpUri: Uri? = null

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { isSuccess ->
        if (isSuccess) {
            latestTmpUri?.let { uri ->
                showUploadDialog(listOf(uri))
            }
        }
    }

    private val pickMultipleMediaLauncher = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            showUploadDialog(uris)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firestore = FirebaseFirestore.getInstance()

        setupRecyclerView()
        fetchTodaysMeals()

        binding.cardManageLeave.setOnClickListener {
            findNavController().navigate(R.id.action_adminDashboardFragment_to_adminLeaveRequestsFragment)
        }

        binding.cardUploadMeal.setOnClickListener {
            showImageSourceDialog()
        }
    }

    private fun showImageSourceDialog() {
        val options = arrayOf("Camera", "Gallery")
        AlertDialog.Builder(requireContext())
            .setTitle("Choose Image Source")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> takeImage()
                    1 -> pickMultipleMediaLauncher.launch(PickVisualMediaRequest.Builder().build())
                }
            }
            .show()
    }

    private fun takeImage() {
        lifecycleScope.launch {
            getTmpFileUri().let {
                latestTmpUri = it
                takePictureLauncher.launch(it)
            }
        }
    }

    private fun getTmpFileUri(): Uri {
        val tmpFile = File.createTempFile("tmp_image_file", ".png", requireContext().cacheDir).apply {
            createNewFile()
            deleteOnExit()
        }
        return FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.provider", tmpFile)
    }

    private fun setupRecyclerView() {
        foodMenuAdapter = FoodMenuAdapter(emptyList())
        binding.foodView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = foodMenuAdapter
        }
    }

    private fun fetchTodaysMeals() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        firestore.collection("food_pics")
            .whereEqualTo("date", today)
            .get()
            .addOnSuccessListener { documents ->
                val foodItems = documents.toObjects(FoodItem::class.java)
                foodMenuAdapter.updateData(foodItems)
            }
    }

    private fun showUploadDialog(imageUris: List<Uri>) {
        // For simplicity, we process one image at a time.
        // A more advanced implementation might use a ViewPager2 to show all images.
        val imageUri = imageUris.first()

        val dialogBinding = DialogUploadMealBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Upload Meal")
            .setView(dialogBinding.root)
            .setPositiveButton("Upload", null)
            .setNegativeButton("Cancel", null)
            .create()

        Glide.with(requireContext()).load(imageUri).into(dialogBinding.ivPreview)

        val mealTimes = arrayOf("Breakfast", "Lunch", "Dinner")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, mealTimes)
        dialogBinding.spinnerMealTime.adapter = adapter

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val label = dialogBinding.etLabel.text.toString().trim()
                val mealTime = dialogBinding.spinnerMealTime.selectedItem.toString()

                if (label.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter a label", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val bytes = requireContext().contentResolver.openInputStream(imageUri)?.readBytes()
                if (bytes != null) {
                    uploadImage(bytes, label, mealTime) { dialog.dismiss() }
                }
            }
        }
        dialog.show()
    }

    private fun uploadImage(bytes: ByteArray, label: String, mealTime: String, onComplete: () -> Unit) {
        lifecycleScope.launch {
            try {
                val imageUrl = uploadToImageKit(bytes)
                saveMealToFirestore(label, imageUrl, mealTime)
                onComplete()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun uploadToImageKit(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val fileName = "img_${System.currentTimeMillis()}.jpg"
        val privateKey = "private_ZO5ybPBCy4KVp51hG7TKBMNr2Ew="
        val credential = Base64.encodeToString("$privateKey:".toByteArray(), Base64.NO_WRAP)

        val client = OkHttpClient()

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, RequestBody.create("image/*".toMediaTypeOrNull(), bytes))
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

        val url = Regex("\"url\":\"(.*?)\"").find(result)?.groupValues?.get(1)?.replace("\\/", "/")
        url ?: throw Exception("URL not found in ImageKit response")
    }

    private fun saveMealToFirestore(name: String, imageUrl: String, mealTime: String) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val foodItem = FoodItem(name, imageUrl, mealTime, today)

        firestore.collection("food_pics").add(foodItem)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Meal uploaded successfully!", Toast.LENGTH_SHORT).show()
                fetchTodaysMeals() // Refresh the list
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Failed to save meal: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
