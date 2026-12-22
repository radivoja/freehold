package freehold.order.domain

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderRepository : JpaRepository<Order, UUID> {
    fun findByCustomerId(customerId: UUID): List<Order>
    fun findByCustomerId(customerId: UUID, pageable: Pageable): Page<Order>
    fun findByStatus(status: OrderStatus): List<Order>
    fun findDistinctByItemsSellerId(sellerId: UUID, pageable: Pageable): Page<Order>

    override fun findAll(pageable: Pageable): Page<Order>
}
