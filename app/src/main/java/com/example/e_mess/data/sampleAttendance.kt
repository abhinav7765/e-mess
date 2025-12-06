package com.example.e_mess.data
// Sample list of students
data class Student(
    val uid: String,
    val name: String,
    val room: String,
    val batch: String,
    var isPresent: Boolean = false
)

// Sample data
val sampleStudents = listOf(
    Student("uid1", "Abhinav Singh", "101", "2025"),
    Student("uid2", "Rohan Sharma", "102", "2025"),
    Student("uid3", "Neha Verma", "103", "2025"),
    Student("uid4", "Priya Singh", "104", "2025")
)
