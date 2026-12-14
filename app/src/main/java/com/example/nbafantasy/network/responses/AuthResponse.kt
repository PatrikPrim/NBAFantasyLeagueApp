package com.example.nbafantasy.network.responses

// Mirrors the AuthResponse DTO in your Spring Boot app
data class AuthResponse(
    val jwt: String // This is the JWT string returned from /auth/login
)