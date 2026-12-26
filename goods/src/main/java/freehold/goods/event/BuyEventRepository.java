package freehold.goods.event;

import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Repository
public class BuyEventRepository {

    private static final String TABLE_NAME = "buy-events";

    private final DynamoDbClient dynamoDbClient;

    public BuyEventRepository(DynamoDbClient dynamoDbClient) {
        this.dynamoDbClient = dynamoDbClient;
    }

    public void save(BuyEvent event) {
        String eventDate = Instant.parse(event.createdAt()).atZone(ZoneOffset.UTC).toLocalDate().toString();

        Map<String, AttributeValue> item = Map.of(
            "landownerId", AttributeValue.fromS(event.landownerId()),
            "eventId", AttributeValue.fromS(event.eventId()),
            "customerId", AttributeValue.fromS(event.customerId()),
            "customerName", AttributeValue.fromS(event.customerName()),
            "goodsName", AttributeValue.fromS(event.goodsName()),
            "amount", AttributeValue.fromN(String.valueOf(event.amount())),
            "createdAt", AttributeValue.fromS(event.createdAt()),
            "eventDate", AttributeValue.fromS(eventDate)
        );

        try {
            dynamoDbClient.putItem(PutItemRequest.builder()
                .tableName(TABLE_NAME)
                .item(item)
                .conditionExpression("attribute_not_exists(eventId)")
                .build());
        } catch (ConditionalCheckFailedException e) {
            // the same event came twice, or the order was cancelled first, nothing to save
        }
    }

    public void markCancelled(CancelEvent event) {
        // the same id the order service gives the buy event
        String eventId = "ORDER#" + event.orderId() + "#GOODS#" + event.goodsId();

        dynamoDbClient.updateItem(UpdateItemRequest.builder()
            .tableName(TABLE_NAME)
            .key(Map.of(
                "landownerId", AttributeValue.fromS(event.landownerId()),
                "eventId", AttributeValue.fromS(eventId)
            ))
            .updateExpression("SET cancelled = :yes")
            .expressionAttributeValues(Map.of(":yes", AttributeValue.fromBool(true)))
            .build());
    }

    public List<BuyEvent> findByDate(String eventDate) {
        QueryRequest query = QueryRequest.builder()
            .tableName(TABLE_NAME)
            .indexName("by-date")
            .keyConditionExpression("eventDate = :d")
            .filterExpression("attribute_not_exists(cancelled)")
            .expressionAttributeValues(Map.of(":d", AttributeValue.fromS(eventDate)))
            .scanIndexForward(false)
            .build();

        List<BuyEvent> events = dynamoDbClient.query(query).items().stream()
            .map(item -> new BuyEvent(
                item.get("eventId").s(),
                item.get("landownerId").s(),
                item.get("customerId").s(),
                item.get("customerName").s(),
                item.get("goodsName").s(),
                Integer.parseInt(item.get("amount").n()),
                item.get("createdAt").s()
            ))
            .toList();

        return events;
    }

    public List<BuyEvent> findByLandownerId(String landownerId) {
        QueryRequest query = QueryRequest.builder()
            .tableName(TABLE_NAME)
            .keyConditionExpression("landownerId = :lid")
            .filterExpression("attribute_not_exists(cancelled)")
            .expressionAttributeValues(Map.of(":lid", AttributeValue.fromS(landownerId)))
            .build();

        List<BuyEvent> events = dynamoDbClient.query(query).items().stream()
            .map(item -> new BuyEvent(
                item.get("eventId").s(),
                item.get("landownerId").s(),
                item.get("customerId").s(),
                item.get("customerName").s(),
                item.get("goodsName").s(),
                Integer.parseInt(item.get("amount").n()),
                item.get("createdAt").s()
            ))
            .toList();

        return events;
    }
}
