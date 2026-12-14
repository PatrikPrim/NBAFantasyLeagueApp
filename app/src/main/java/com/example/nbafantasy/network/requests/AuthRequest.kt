package com.example.nbafantasy.network.requests

// Mirrors the AuthRequest DTO in your Spring Boot app
data class AuthRequest(
    val username: String,
    val password: String
    // We omit email here for simplicity, focusing only on login fields for now.
    // If you need registration, you'll update this class or create a RegisterRequest.
)