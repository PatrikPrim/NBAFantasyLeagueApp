package com.example.nbafantasy.network

import retrofit2.HttpException

/**
 * Turns a failed API call into a user-facing message. Backend validation errors
 * are returned as plain-text response bodies, so prefer those over the HTTP status text.
 */
fun Exception.toUserMessage(fallback: String = "Unexpected error"): String {
    if (this is HttpException) {
        val body = response()?.errorBody()?.string()
        if (!body.isNullOrBlank()) return body
    }
    return message ?: fallback
}
