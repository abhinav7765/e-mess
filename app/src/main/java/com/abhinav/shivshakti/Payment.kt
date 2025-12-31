package com.abhinav.shivshakti

import com.google.firebase.Timestamp

data class Payment(
    val amount: Double? = null,
    val timestamp: Timestamp? = null,
    val paymentMethod: String? = null,
    val adminName: String? = null
)
