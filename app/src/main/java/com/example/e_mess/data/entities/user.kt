package com.example.e_mess.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val username: String,
    val password: String,
    val name: String,
    val regNo: String,
    val mobNo: Long,
    val batch: String,
    val roomNo: Int,
    val branch: String,
    val isHosteller: Boolean
)
