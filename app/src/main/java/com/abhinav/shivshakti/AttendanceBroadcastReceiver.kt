package com.abhinav.shivshakti

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class AttendanceBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.intent.action.BOOT_COMPLETED") {
            val workRequest = OneTimeWorkRequestBuilder<DailyAttendanceWorker>().build()
            WorkManager.getInstance(context).enqueue(workRequest)
        }
    }
}
