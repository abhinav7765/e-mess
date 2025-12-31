package com.abhinav.shivshakti

import android.Manifest
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.abhinav.shivshakti.databinding.DialogSendNotificationBinding
import com.abhinav.shivshakti.databinding.DialogUploadMealBinding
import com.abhinav.shivshakti.databinding.FragmentAdminDashboardBinding
import com.abhinav.shivshakti.utils.SessionManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class AdminDashboardFragment : Fragment(), BalanceCalculator.CalculationListener, MealUploader.UploadListener, NotificationSender.NotificationSendListener, HolidayManager.HolidayManagerListener {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore
    private lateinit var foodMenuAdapter: FoodMenuAdapter
    private var latestTmpUri: Uri? = null
    private val capturedImageUris = mutableListOf<Uri>()
    private var workRequestId: UUID? = null
    private lateinit var sessionManager: SessionManager
    private var locationId: String? = null
    private var progressDialog: AlertDialog? = null

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) takeImageAfterPermissionGranted() else Toast.makeText(
                requireContext(),
                "Camera permission is required",
                Toast.LENGTH_SHORT
            ).show()
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { isSuccess ->
            if (isSuccess) {
                latestTmpUri?.let { capturedImageUris.add(it) }
                askForAnotherPicture()
            }
        }

    private val pickMultipleMediaLauncher =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isNotEmpty()) showUploadDialog(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(requireContext())
        if (sessionManager.getUserRole() != "SuperAdmin") {
            arguments?.let {
                locationId = it.getString(ARG_LOCATION_ID)
            }
            if (locationId == null) {
                locationId = sessionManager.getLocationId()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        firestore = FirebaseFirestore.getInstance()

        val role = sessionManager.getUserRole()
        val name = sessionManager.getUserName()
        binding.welcomeText.text = "Welcome $name ($role)"

        if (sessionManager.getUserRole() == "SuperAdmin") {
            if (locationId == null) {
                locationId = sessionManager.getLocationId()
            }
            setupLocationSpinner()
        } else {
            binding.locationSpinner.visibility = View.GONE
        }

        setupRecyclerView()
        fetchMeals()
        setupNotificationBadge()

        binding.ivNotification.setOnClickListener {
            findNavController().navigate(R.id.action_adminDashboardFragment_to_notificationsFragment)
        }

        binding.cardManageLeave.setOnClickListener {
            val bundle = Bundle()
            bundle.putString("locationId", locationId)
            findNavController().navigate(R.id.action_adminDashboardFragment_to_adminLeaveRequestsFragment, bundle)
        }

        binding.cardViewFeedbacks.setOnClickListener {
            val bundle = Bundle()
            bundle.putString("locationId", locationId)
            findNavController().navigate(R.id.action_adminDashboardFragment_to_adminFeedbacksFragment, bundle)
        }

        binding.cardUploadMeal.setOnClickListener { showImageSourceDialog() }

        binding.cardSubscriptions.setOnClickListener {
            findNavController().navigate(R.id.action_adminDashboardFragment_to_adminSubscriptionsFragment)
        }

        binding.cardSendNotification.setOnClickListener { showSendNotificationDialog() }

        binding.cardMarkHoliday.setOnClickListener { showDatePicker() }

        binding.cardSyncAttendance.setOnClickListener {
            val workRequest = OneTimeWorkRequestBuilder<DailyAttendanceWorker>().build()
            workRequestId = workRequest.id
            WorkManager.getInstance(requireContext()).enqueue(workRequest)
            workRequestId?.let { observeWork(it) }
        }

        binding.cardCalculateBalance.setOnClickListener {
            showBalanceCalculationConfirmationDialog()
        }
    }

    private fun showBalanceCalculationConfirmationDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Confirm Balance Calculation")
            .setMessage("This will calculate and update balances for all users for the previous month. Are you sure you want to proceed?")
            .setPositiveButton("Confirm") { _, _ ->
                val balanceCalculator = BalanceCalculator(firestore, this)
                lifecycleScope.launch {
                    balanceCalculator.calculate(locationId!!)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onProgress(message: String) {
        if (progressDialog == null) {
            val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_progress, null)
            progressDialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(false)
                .create()
            progressDialog?.show()
        }
        val tvProgressCount = progressDialog?.findViewById<TextView>(R.id.tvProgressCount)
        tvProgressCount?.text = message
    }

    override fun onComplete(message: String) {
        progressDialog?.dismiss()
        progressDialog = null
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun onError(message: String) {
        progressDialog?.dismiss()
        progressDialog = null
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    override fun onUploadProgress(message: String) {
        onProgress(message)
    }

    override fun onUploadComplete(message: String) {
        onComplete(message)
        fetchMeals()
    }

    override fun onUploadError(message: String) {
        onError(message)
    }

    override fun onNotificationSent(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onNotificationFailed(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onHolidayMarked(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onHolidayMarkError(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    private fun setupLocationSpinner() {
        binding.locationSpinner.visibility = View.VISIBLE
        if (AppConstants.messLocationList.isEmpty()) {
            Toast.makeText(requireContext(), "Error: No mess locations have been configured.", Toast.LENGTH_LONG).show()
            binding.locationSpinner.isEnabled = false
            return
        }

        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, AppConstants.messLocationList)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.locationSpinner.adapter = adapter

        binding.locationSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selectedLocationName = AppConstants.messLocationList[position]
                val selectedLocationId = AppConstants.messLocationMap[selectedLocationName]
                selectedLocationId?.let {
                    locationId = it
                    fetchMeals()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // Do nothing
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val datePickerDialog = DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                val selectedDate = Calendar.getInstance()
                selectedDate.set(year, month, dayOfMonth)
                val holidayManager = HolidayManager(firestore, this)
                lifecycleScope.launch {
                    holidayManager.markAsHoliday(selectedDate.time, locationId!!)
                }
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePickerDialog.show()
    }

    private fun showSendNotificationDialog() {
        val dialogBinding = DialogSendNotificationBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Send Notification")
            .setView(dialogBinding.root)
            .setPositiveButton("Send", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title = dialogBinding.etNotificationTitle.text.toString().trim()
                val message = dialogBinding.etNotificationMessage.text.toString().trim()

                if (title.isNotEmpty() && message.isNotEmpty()) {
                    val notificationSender = NotificationSender(this)
                    lifecycleScope.launch {
                        notificationSender.sendNotification(title, message, locationId!!)
                    }
                    dialog.dismiss()
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Please enter a title and message",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        dialog.show()
    }

    private fun setupNotificationBadge() {
        lifecycleScope.launch {
            val dao = AppDatabase.getDatabase(requireContext()).notificationDao()
            dao.getNotificationCount().collect {
                if (it > 0) {
                    binding.notificationCountBadge.visibility = View.VISIBLE
                    binding.notificationCountBadge.text = it.toString()
                } else {
                    binding.notificationCountBadge.visibility = View.GONE
                }
            }
        }
    }

    private fun observeWork(id: UUID) {
        WorkManager.getInstance(requireContext()).getWorkInfoByIdLiveData(id)
            .observe(viewLifecycleOwner) { workInfo ->
                when (workInfo?.state) {
                    WorkInfo.State.ENQUEUED -> {
                        Toast.makeText(
                            requireContext(),
                            "Attendance sync started",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        Toast.makeText(
                            requireContext(),
                            "Attendance sync succeeded",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    WorkInfo.State.FAILED -> {
                        Toast.makeText(
                            requireContext(),
                            "Attendance sync failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    else -> {}
                }
            }
    }

    private fun setupRecyclerView() {
        foodMenuAdapter = FoodMenuAdapter()
        binding.foodView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = foodMenuAdapter
        }
    }

    private fun fetchMeals() {
        lifecycleScope.launch {
             if (_binding == null || !isAdded) return@launch
            val locationId = this@AdminDashboardFragment.locationId
            if (locationId == null) {
                Toast.makeText(
                    requireContext(),
                    "Failed to fetch meals: Location not found",
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            try {
                val querySnapshot =
                    firestore.collection("locations").document(locationId).collection("food_pics")
                        .orderBy("date", Query.Direction.DESCENDING)
                        .get().await()

                val foodItems = querySnapshot.toObjects(FoodItem::class.java)

                val displayableItems = mutableListOf<DisplayableItem>()
                var lastDate = ""
                foodItems.forEach {
                    if (it.date != lastDate) {
                        displayableItems.add(DisplayableItem.Header(it.date))
                        lastDate = it.date
                    }
                    displayableItems.add(DisplayableItem.Meal(it))
                }

                foodMenuAdapter.submitList(displayableItems)
            } catch (e: Exception) {
                 if (_binding == null || !isAdded) return@launch
                Toast.makeText(
                    requireContext(),
                    "Failed to fetch meals: ${e.message}",
                    Toast.LENGTH_SHORT
                )
                    .show()
            }
        }
    }

    private fun showImageSourceDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Choose Image Source")
            .setItems(arrayOf("Camera", "Gallery")) { _, which ->
                when (which) {
                    0 -> takeImage()
                    1 -> pickMultipleMediaLauncher.launch("image/*")
                }
            }.show()
    }

    private fun takeImage() {
        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            takeImageAfterPermissionGranted()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun takeImageAfterPermissionGranted() {
        lifecycleScope.launch {
            getTmpFileUri().let {
                latestTmpUri = it
                takePictureLauncher.launch(it)
            }
        }
    }

    private fun getTmpFileUri(): Uri {
        val tmpFile =
            File.createTempFile("tmp_image_file", ".png", requireContext().cacheDir).apply {
                createNewFile()
                deleteOnExit()
            }
        return FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.provider",
            tmpFile
        )
    }

    private fun askForAnotherPicture() {
        AlertDialog.Builder(requireContext())
            .setTitle("Add another photo?")
            .setPositiveButton("Add More") { _, _ -> takeImage() }
            .setNegativeButton("Done") { _, _ -> showUploadDialog(capturedImageUris) }
            .show()
    }

    private fun showUploadDialog(imageUris: List<Uri>) {
        if (imageUris.isEmpty()) return

        val dialogBinding = DialogUploadMealBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Upload Meal")
            .setView(dialogBinding.root)
            .setPositiveButton("Upload", null)
            .setNegativeButton("Cancel") { _, _ -> capturedImageUris.clear() }
            .create()

        val adapter = ImageGridAdapter(imageUris)
        dialogBinding.imagePreviewGrid.adapter = adapter
        dialogBinding.imagePreviewGrid.layoutManager = GridLayoutManager(requireContext(), 3)

        val mealTimes = arrayOf("Breakfast", "Lunch", "Dinner")
        dialogBinding.spinnerMealTime.adapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, mealTimes)

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { button ->
                val label = dialogBinding.etLabel.text.toString().trim()
                if (label.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter a label", Toast.LENGTH_SHORT)
                        .show()
                    return@setOnClickListener
                }
                button.isEnabled = false
                val mealUploader = MealUploader(requireContext(), firestore, this)
                lifecycleScope.launch {
                    mealUploader.uploadImages(
                        imageUris,
                        label,
                        dialogBinding.spinnerMealTime.selectedItem.toString(),
                        locationId!!
                    )
                }
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_LOCATION_ID = "location_id"

        fun newInstance(locationId: String) =
            AdminDashboardFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_LOCATION_ID, locationId)
                }
            }
    }
}
