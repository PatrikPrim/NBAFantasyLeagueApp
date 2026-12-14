package com.example.nbafantasy.network

import com.example.nbafantasy.data.DataStoreManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val dataStoreManager: DataStoreManager) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        // We must run synchronously to block the network request until we get the token
        val token = runBlocking {
            dataStoreManager.getJwtToken()
        }

        val request = chain.request()

        // 1. Check if we have a token and if the request isn't the login/register call
        if (token != null && !request.url.encodedPath.contains("/auth")) {

            // 2. Add the Authorization header
            val newRequest = request.newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()

            return chain.proceed(newRequest)
        }

        // 3. If no token or if it's the login call, proceed without modification
        return chain.proceed(request)
    }
}