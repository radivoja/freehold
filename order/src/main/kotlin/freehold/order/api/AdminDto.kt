package freehold.order.api

data class AdminUserResponse(
    val sub: String,
    val email: String,
    val role: String?,
    val createdAt: String?
)
