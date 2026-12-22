package freehold.order.api

import freehold.order.service.CartService
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/cart")
class CartController(private val cartService: CartService) {

    @GetMapping("/{customerId}")
    fun getCart(@PathVariable customerId: UUID, @AuthenticationPrincipal jwt: Jwt): List<CartItemResponse> {
        jwt.checkOwner(customerId)
        return cartService.getCart(customerId)
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun addItem(@RequestBody request: AddToCartRequest, @AuthenticationPrincipal jwt: Jwt): CartItemResponse {
        jwt.checkOwner(request.customerId)
        return cartService.addItem(request)
    }

    @PatchMapping("/{id}")
    fun updateQuantity(@PathVariable id: UUID, @RequestParam quantity: Int, @AuthenticationPrincipal jwt: Jwt): CartItemResponse {
        cartService.getOwner(id)?.let { jwt.checkOwner(it) }
        return cartService.updateQuantity(id, quantity)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun removeItem(@PathVariable id: UUID, @AuthenticationPrincipal jwt: Jwt) {
        cartService.getOwner(id)?.let { jwt.checkOwner(it) }
        cartService.removeItem(id)
    }

    @DeleteMapping("/clear/{customerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun clearCart(@PathVariable customerId: UUID, @AuthenticationPrincipal jwt: Jwt) {
        jwt.checkOwner(customerId)
        cartService.clearCart(customerId)
    }
}
