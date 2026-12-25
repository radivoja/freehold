package freehold.order.event

data class BuyEvent (
    val eventId : String,
    val landownerId : String,
    val customerId : String,
    val customerName : String,
    val goodsName : String,
    val amount : Int,
    val createdAt : String
)