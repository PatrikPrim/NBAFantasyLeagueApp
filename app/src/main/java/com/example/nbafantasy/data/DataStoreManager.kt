package com.example.nbafantasy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

// 1. Define the DataStore name and key
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
private val JWT_KEY = stringPreferencesKey("jwt_token")

class DataStoreManager(private val context: Context) {

    // 2. Save the token
    suspend fun saveJwtToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[JWT_KEY] = token
        }
    }

    // 3. Retrieve the token (Blocking call for use in the Interceptor)
    suspend fun getJwtToken(): String? {
        val preferences = context.dataStore.data.first()
        return preferences[JWT_KEY]
    }

    // 4. Clear the token on logout
    suspend fun clearJwtToken() {
        context.dataStore.edit { preferences ->
            preferences.remove(JWT_KEY)
        }
    }
}