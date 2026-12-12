package freehold.order.api

import freehold.order.domain.OrderStatus
import freehold.order.service.OrderService
import org.springframework.data.domain.Page
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/orders")
class OrderController(private val orderService: OrderService) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createOrder(@RequestBody request: CreateOrderRequest): OrderResponse =
        orderService.createOrder(request)

    @GetMapping("/{id}")
    fun getOrder(@PathVariable id: UUID): OrderResponse =
        orderService.getOrder(id)

    @GetMapping
    fun getAllOrders(@RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "10") size: Int,
        @RequestParam(defaultValue = "createdAt") sort: String, @RequestParam(defaultValue = "desc") direction: String,
        @RequestParam(required = false) search: String?):
            Page<OrderResponse> = orderService.searchAll(search, page, size, sort, direction)

    @GetMapping("/customer/{customerId}")
    fun getOrdersByCustomer(@PathVariable customerId: UUID): List<OrderResponse> =
        orderService.getOrdersByCustomer(customerId)

    @GetMapping("/seller/{sellerId}")
    fun getOrdersBySeller(@PathVariable sellerId: UUID,
        @RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "10") size: Int,
        @RequestParam(defaultValue = "createdAt") sort: String, @RequestParam(defaultValue = "desc") direction: String):
            Page<OrderResponse> = orderService.getOrdersBySeller(sellerId, page, size, sort, direction)

    @PatchMapping("/{id}/status")
    fun updateStatus(
        @PathVariable id: UUID,
        @RequestParam status: OrderStatus
    ): OrderResponse = orderService.updateStatus(id, status)

    @PatchMapping("/{id}/cancel")
    fun cancelOrder(@PathVariable id: UUID): OrderResponse =
        orderService.cancelOrder(id)
}
