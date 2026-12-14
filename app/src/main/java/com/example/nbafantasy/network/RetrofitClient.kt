package com.example.nbafantasy.network

import android.content.Context
import com.example.nbafantasy.data.DataStoreManager
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Base URL MUST use 10.0.2.2 for the Android Emulator to reach your host machine
private const val BASE_URL = "http://10.0.2.2:8080/"

object RetrofitClient {
    private lateinit var retrofit: Retrofit

    // Function to initialize the client with the application context
    fun initialize(context: Context) {

        val dataStoreManager = DataStoreManager(context)

        // 1. Logging Interceptor (optional but helpful for seeing request/response bodies)
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        // 2. OkHttp Client (includes the Auth Interceptor)
        val httpClient = OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor(AuthInterceptor(dataStoreManager)) // <-- Add our custom interceptor
            .build()

        // 3. Build Retrofit
        retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(httpClient) // <-- Use the customized client
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    // Lazy initialization of the API service interface
    val nbaApiService: NbaApiService by lazy {
        if (!::retrofit.isInitialized) {
            throw IllegalStateException("RetrofitClient not initialized. Call initialize() first.")
        }
        retrofit.create(NbaApiService::class.java)
    }
}