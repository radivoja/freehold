package freehold.order.event

import freehold.order.domain.Order
import io.awspring.cloud.sqs.operations.SqsTemplate
import org.springframework.stereotype.Component

private const val QUEUE_NAME = "order-events"

@Component
class BuyEventProducer(private val sqsTemplate: SqsTemplate) {
    
    fun publish(order: Order, customerName: String) {
        order.items.forEach { item ->
            val event = BuyEvent(
                eventId = "ORDER#${order.id}#GOODS#${item.goodsId}",
                landownerId = item.sellerId.toString(),
                customerId = order.customerId.toString(),
                customerName = customerName,
                goodsName = item.goodsName,
                amount = item.quantity,
                createdAt = java.time.Instant.now().toString()
            )
            sqsTemplate.send(QUEUE_NAME, event)
        }
    }
}
