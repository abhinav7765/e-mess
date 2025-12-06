package com.example.e_mess.data.repository

import com.example.e_mess.data.dao.UserDao
import com.example.e_mess.data.entities.User

class UserRepository(private val userDao: UserDao) {

    suspend fun insertUser(user: User) {
        userDao.insertUser(user)
    }

    suspend fun getUserByUsername(username: String): User? {
        return userDao.getUserByUsername(username)
    }
}
