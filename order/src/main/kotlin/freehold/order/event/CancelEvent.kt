package freehold.order.event

data class CancelEvent(
    val orderId: String,
    val goodsId: String,
    val landownerId: String
)
