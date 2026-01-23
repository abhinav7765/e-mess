package com.abhinav.shivshakti

import com.google.firebase.firestore.PropertyName

data class User(
    @get:PropertyName("uid") @set:PropertyName("uid") var uid: String = "",
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("email") @set:PropertyName("email") var email: String = "",
    @get:PropertyName("mobNo") @set:PropertyName("mobNo") var mobNo: String = "",
    @get:PropertyName("batch") @set:PropertyName("batch") var batch: String = "",
    @get:PropertyName("isHosteller") @set:PropertyName("isHosteller") var isHosteller: Boolean = false,
    @get:PropertyName("roomNo") @set:PropertyName("roomNo") var roomNo: Long? = null,
    @get:PropertyName("subscribed") @set:PropertyName("subscribed") var subscribed: Boolean = false
)
