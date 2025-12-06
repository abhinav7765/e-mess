package com.example.e_mess.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance")
data class Attendance(
    @PrimaryKey val date: String,                  // "yyyy-MM-dd"
    val status: AttendanceStatus,                  // PRESENT or LEAVE
    val reason: String? = null                     // optional for leave
)

enum class AttendanceStatus {
    PRESENT,
    LEAVE,
    ABSENT
}
