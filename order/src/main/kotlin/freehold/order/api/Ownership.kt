package freehold.order.api

import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

fun Jwt.isAdmin(): Boolean = getClaimAsStringList("cognito:groups")?.contains("ADMIN") ?: false

fun Jwt.checkOwner(ownerId: UUID) {
    if (!isAdmin() && subject != ownerId.toString()) {
        throw ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own orders and cart")
    }
}
