package freehold.goods.event;

public record CancelEvent(
    String orderId,
    String goodsId,
    String landownerId
) {
}
