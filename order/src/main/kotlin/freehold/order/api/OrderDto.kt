package freehold.order.api

import freehold.order.domain.Order
import freehold.order.domain.OrderItem
import freehold.order.domain.OrderStatus
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

data class CreateOrderItemRequest(
    val goodsId: UUID,
    val quantity: Int,
    val unitPrice: BigDecimal
)

data class CreateOrderRequest(
    val customerId: UUID,
    val items: List<CreateOrderItemRequest>
)

data class OrderItemResponse(
    val id: UUID,
    val goodsId: UUID,
    val goodsName: String,
    val sellerId: UUID,
    val quantity: Int,
    val unitPrice: BigDecimal
)

data class OrderResponse(
    val id: UUID,
    val customerId: UUID,
    val totalPrice: BigDecimal,
    val status: OrderStatus,
    val items: List<OrderItemResponse>,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime?
)

fun OrderItem.toResponse() = OrderItemResponse(
    id = id!!,
    goodsId = goodsId,
    goodsName = goodsName,
    sellerId = sellerId,
    quantity = quantity,
    unitPrice = unitPrice
)

fun Order.toResponse() = OrderResponse(
    id = id!!,
    customerId = customerId,
    totalPrice = totalPrice,
    status = status,
    items = items.map { it.toResponse() },
    createdAt = createdAt,
    updatedAt = updatedAt
)
