package com.example.nbafantasy.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.nbafantasy.data.DataStoreManager

// Factory class to instantiate the AuthViewModel with its dependency
class AuthViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            // Pass the DataStoreManager to the ViewModel
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(DataStoreManager(context)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}