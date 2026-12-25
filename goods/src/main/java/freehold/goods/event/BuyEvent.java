package freehold.goods.event;

public record BuyEvent(
    String eventId,
    String landownerId,
    String customerId,
    String customerName,
    String goodsName,
    int amount,
    String createdAt
) 
{
    
}
