package freehold.order.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.util.UUID

@Entity
@Table(name = "order_items")
class OrderItem(

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    var order: Order? = null,

    @Column(name = "goods_id", nullable = false)
    var goodsId: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    var goodsName: String = "",

    @Column(name = "seller_id", nullable = false)
    var sellerId: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    var quantity: Int = 0,

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    var unitPrice: BigDecimal = BigDecimal.ZERO
)
