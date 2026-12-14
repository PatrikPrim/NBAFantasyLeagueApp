package com.example.nbafantasy

import android.app.Application
import com.example.nbafantasy.network.RetrofitClient

class NbaFantasyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RetrofitClient.initialize(this) // Initialize the client here
    }
}