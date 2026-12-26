package freehold.order.event

import freehold.order.domain.Order
import io.awspring.cloud.sqs.operations.SqsTemplate
import org.springframework.stereotype.Component

private const val QUEUE_NAME = "order-cancelled-events"

@Component
class CancelEventProducer(private val sqsTemplate: SqsTemplate) {

    fun sendCancelEvent(order: Order) {
        order.items.forEach { item ->
            val event = CancelEvent(
                orderId = order.id.toString(),
                goodsId = item.goodsId.toString(),
                landownerId = item.sellerId.toString()
            )
            sqsTemplate.send(QUEUE_NAME, event)
        }
    }
}
