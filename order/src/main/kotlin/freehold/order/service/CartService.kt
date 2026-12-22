package freehold.order.service

import freehold.order.api.AddToCartRequest
import freehold.order.api.CartItemResponse
import freehold.order.api.toResponse
import freehold.order.domain.CartItem
import freehold.order.domain.CartItemRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class CartService(
    private val cartItemRepository: CartItemRepository
) {

    fun getCart(customerId: UUID): List<CartItemResponse> =
        cartItemRepository.findByCustomerId(customerId).map { it.toResponse() }

    fun getOwner(id: UUID): UUID? = cartItemRepository.findByIdOrNull(id)?.customerId

    fun addItem(request: AddToCartRequest): CartItemResponse {
        val existing = cartItemRepository.findByCustomerIdAndGoodsId(request.customerId, request.goodsId)
        if (existing != null) {
            existing.quantity += 1
            return cartItemRepository.save(existing).toResponse()
        }
        val item = CartItem(
            customerId = request.customerId,
            goodsId = request.goodsId,
            goodsName = request.goodsName,
            sellerId = request.sellerId,
            unitPrice = request.unitPrice,
            quantity = 1
        )
        return cartItemRepository.save(item).toResponse()
    }

    fun updateQuantity(id: UUID, quantity: Int): CartItemResponse {
        val item = cartItemRepository.findById(id)
            .orElseThrow { NoSuchElementException("Cart item $id not found") }
        item.quantity = quantity
        return cartItemRepository.save(item).toResponse()
    }

    fun removeItem(id: UUID) {
        cartItemRepository.deleteById(id)
    }

    @Transactional
    fun clearCart(customerId: UUID) {
        cartItemRepository.deleteByCustomerId(customerId)
    }
}
