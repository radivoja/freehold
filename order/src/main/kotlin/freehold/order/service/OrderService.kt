package freehold.order.service

import freehold.order.api.CreateOrderRequest
import freehold.order.api.OrderResponse
import freehold.order.api.toResponse
import freehold.order.domain.Order
import freehold.order.domain.OrderItem
import freehold.order.domain.OrderRepository
import freehold.order.domain.OrderStatus
import freehold.order.event.BuyEventProducer
import freehold.order.event.CancelEventProducer
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

// what an order needs from goods, all null when the goods do not exist
data class GoodsInfo(
    val name: String?,
    val ownerId: UUID?,
    val price: BigDecimal?
)

@Service
class OrderService(
    private val orderRepository: OrderRepository,
    private val goodsRestClient: RestClient,
    private val buyEventProducer: BuyEventProducer,
    private val cancelEventProducer: CancelEventProducer
)

{
    private val log = LoggerFactory.getLogger(OrderService::class.java)

    fun buy(request: CreateOrderRequest, customerName: String): OrderResponse {

        val order = Order(
            customerId = request.customerId,
            status = OrderStatus.PENDING,
            createdAt = LocalDateTime.now()
        )

        val items = request.items.map { item ->
            if (item.quantity < 1) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be at least 1")
            }

            val goods = goodsRestClient.get()
                .uri("/{id}", item.goodsId)
                .retrieve().body(GoodsInfo::class.java)

            if (goods?.name == null || goods.ownerId == null || goods.price == null) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "Some goods in your cart are no longer for sale")
            }

            // unitPrice is the price the customer saw, it can be old
            if (goods.price.compareTo(item.unitPrice) != 0) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "${goods.name} now costs ${goods.price} RSD, remove it from the cart and add it again")
            }

            OrderItem(
                order = order,
                goodsId = item.goodsId,
                goodsName = goods.name,
                sellerId = goods.ownerId,
                quantity = item.quantity,
                unitPrice = goods.price
            )
        }

        order.items = items.toMutableList()
        order.totalPrice = items.sumOf {
            it.unitPrice * it.quantity.toBigDecimal()
        }

        val savedOrder = orderRepository.save(order)

        try {
            val reserveBody = mapOf("items" to items.map { mapOf("goodsId" to it.goodsId, "quantity" to it.quantity) })

            goodsRestClient.post()
                .uri("/reserve")
                .contentType(MediaType.APPLICATION_JSON)
                .body(reserveBody)
                .retrieve()
                .toBodilessEntity()

            savedOrder.status = OrderStatus.PLACED
            savedOrder.updatedAt = LocalDateTime.now()
            orderRepository.save(savedOrder)
            log.info("Order {} placed successfully", savedOrder.id)

        } catch (e: Exception) {
            savedOrder.status = OrderStatus.FAILED
            savedOrder.updatedAt = LocalDateTime.now()
            orderRepository.save(savedOrder)
            log.error("Reserve failed for order {}: {}", savedOrder.id, e.message)
            throw ResponseStatusException(HttpStatus.CONFLICT, "Stock reservation failed")
        }

        buyEventProducer.publish(order, customerName)

        return savedOrder.toResponse()
    }

    fun cancelOrder(id: UUID): OrderResponse {
        val order = orderRepository.findById(id)
            .orElseThrow { NoSuchElementException("Order $id not found") }

        if (order.status != OrderStatus.PLACED) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PLACED orders can be cancelled")
        }

        order.status = OrderStatus.CANCELLING
        order.updatedAt = LocalDateTime.now()
        orderRepository.save(order)

        try {
            val restoreBody = mapOf("items" to order.items.map { mapOf("goodsId" to it.goodsId, "quantity" to it.quantity) })

            goodsRestClient.post()
                .uri("/restore")
                .contentType(MediaType.APPLICATION_JSON)
                .body(restoreBody)
                .retrieve()
                .toBodilessEntity()

            order.status = OrderStatus.CANCELLED
            order.updatedAt = LocalDateTime.now()
            orderRepository.save(order)
            log.info("Order {} cancelled successfully", order.id)

        } catch (e: Exception) {
            order.status = OrderStatus.PLACED
            order.updatedAt = LocalDateTime.now()
            orderRepository.save(order)
            log.error("Restore failed for order {}: {}", order.id, e.message)
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not restore stock, try again later")
        }

        try {
            cancelEventProducer.sendCancelEvent(order)
        } catch (e: Exception) {
            log.error("Cancel event failed for order {}: {}", order.id, e.message)
        }

        return order.toResponse()
    }

    fun getOrder(id: UUID): OrderResponse =
        orderRepository.findById(id)
            .orElseThrow { NoSuchElementException("Order $id not found") }
            .toResponse()

    fun getOrdersByCustomer(customerId: UUID): List<OrderResponse> =
        orderRepository.findByCustomerId(customerId).map { it.toResponse() }

    fun getAllOrders(): List<OrderResponse> =
        orderRepository.findAll().map { it.toResponse() }

    fun searchAll(search: String?, page: Int, size: Int, sort: String, direction: String): Page<OrderResponse> {
        val dir = if (direction.equals("asc", ignoreCase = true)) Sort.Direction.ASC else Sort.Direction.DESC
        val pageable = PageRequest.of(page, size, Sort.by(dir, sort))
        val result = orderRepository.findAll(pageable)
        return result.map { it.toResponse() }
    }

    fun getOrdersByCustomer(customerId: UUID, page: Int, size: Int, sort: String, direction: String): Page<OrderResponse> {
        val dir = if (direction.equals("asc", ignoreCase = true)) Sort.Direction.ASC else Sort.Direction.DESC
        val pageable = PageRequest.of(page, size, Sort.by(dir, sort))
        return orderRepository.findByCustomerId(customerId, pageable).map { it.toResponse() }
    }

    fun getOrdersBySeller(sellerId: UUID, page: Int, size: Int, sort: String, direction: String): Page<OrderResponse> {
        val dir = if (direction.equals("asc", ignoreCase = true)) Sort.Direction.ASC else Sort.Direction.DESC
        val pageable = PageRequest.of(page, size, Sort.by(dir, sort))
        return orderRepository.findDistinctByItemsSellerId(sellerId, pageable).map { it.toResponse() }
    }

    fun updateStatus(id: UUID, status: OrderStatus): OrderResponse {
        val order = orderRepository.findById(id)
            .orElseThrow { NoSuchElementException("Order $id not found") }
        order.status = status
        order.updatedAt = LocalDateTime.now()
        return orderRepository.save(order).toResponse()
    }
}
