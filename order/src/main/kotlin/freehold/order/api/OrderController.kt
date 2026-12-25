package freehold.order.api

import freehold.order.domain.OrderStatus
import freehold.order.service.OrderService
import org.springframework.data.domain.Page
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@RestController
@RequestMapping("/orders")
class OrderController(private val orderService: OrderService) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun buy(@RequestBody request: CreateOrderRequest, @AuthenticationPrincipal jwt: Jwt): OrderResponse {
        jwt.checkOwner(request.customerId)
        return orderService.buy(request, jwt.getClaimAsString("email") ?: "")
    }

    @GetMapping("/{id}")
    fun getOrder(@PathVariable id: UUID, @AuthenticationPrincipal jwt: Jwt): OrderResponse =
        orderService.getOrder(id).also { jwt.checkOwner(it.customerId) }

    @GetMapping
    fun getAllOrders(@RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "10") size: Int,
        @RequestParam(defaultValue = "createdAt") sort: String, @RequestParam(defaultValue = "desc") direction: String,
        @RequestParam(required = false) search: String?, @AuthenticationPrincipal jwt: Jwt):
            Page<OrderResponse> =
                if (jwt.isAdmin()) orderService.searchAll(search, page, size, sort, direction)
                else orderService.getOrdersByCustomer(UUID.fromString(jwt.subject), page, size, sort, direction)

    @GetMapping("/customer/{customerId}")
    fun getOrdersByCustomer(@PathVariable customerId: UUID, @AuthenticationPrincipal jwt: Jwt): List<OrderResponse> {
        jwt.checkOwner(customerId)
        return orderService.getOrdersByCustomer(customerId)
    }

    @GetMapping("/seller/{sellerId}")
    fun getOrdersBySeller(@PathVariable sellerId: UUID,
        @RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "10") size: Int,
        @RequestParam(defaultValue = "createdAt") sort: String, @RequestParam(defaultValue = "desc") direction: String,
        @AuthenticationPrincipal jwt: Jwt): Page<OrderResponse> {
        jwt.checkOwner(sellerId)
        return orderService.getOrdersBySeller(sellerId, page, size, sort, direction)
    }

    @PatchMapping("/{id}/status")
    fun updateStatus(
        @PathVariable id: UUID,
        @RequestParam status: OrderStatus
    ): OrderResponse = orderService.updateStatus(id, status)

    @PatchMapping("/{id}/cancel")
    fun cancelOrder(@PathVariable id: UUID, @AuthenticationPrincipal jwt: Jwt): OrderResponse {
        jwt.checkOwner(orderService.getOrder(id).customerId)
        return orderService.cancelOrder(id)
    }

    // so the web app can show the reason instead of "409 Conflict"
    @ExceptionHandler(ResponseStatusException::class)
    fun showReason(e: ResponseStatusException) = ResponseEntity.status(e.statusCode).body(mapOf("message" to e.reason))
}
