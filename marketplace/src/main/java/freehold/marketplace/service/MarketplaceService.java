package freehold.marketplace.service;

import freehold.marketplace.api.MarketplaceListingDto;
import freehold.marketplace.domain.Goods;
import freehold.marketplace.domain.GoodsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BatchGetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.BatchGetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.KeysAndAttributes;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MarketplaceService {

    private final GoodsRepository goodsRepository;
    private final DynamoDbClient dynamoDbClient;

    @Value("${dynamodb.users-table:freehold-users}")
    private String usersTable;

    public Page<MarketplaceListingDto> search(String search, int page, int size, String sort, String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sort));

        Page<Goods> result = (search == null || search.isBlank())
                ? goodsRepository.findByQuantityForMarketGreaterThan(0, pageable)
                : goodsRepository.findByNameContainingIgnoreCaseAndQuantityForMarketGreaterThan(search, 0, pageable);

        Set<UUID> ownerIds = result.getContent().stream()
                .map(Goods::getOwnerId)
                .collect(Collectors.toSet());

        Map<UUID, String> sellerNames = lookupSellerNames(ownerIds);

        return result.map(g -> toDto(g, sellerNames));
    }

    private MarketplaceListingDto toDto(Goods goods, Map<UUID, String> sellerNames) {
        MarketplaceListingDto dto = new MarketplaceListingDto();
        dto.setId(goods.getId());
        dto.setName(goods.getName());
        dto.setSubcategory(goods.getSubcategory().name());
        dto.setOwnerId(goods.getOwnerId());
        dto.setSellerName(sellerNames.getOrDefault(goods.getOwnerId(), goods.getOwnerId().toString()));
        dto.setPrice(goods.getPrice());
        dto.setQuantityForMarket(goods.getQuantityForMarket());
        return dto;
    }

    private Map<UUID, String> lookupSellerNames(Set<UUID> ownerIds) {
        if (ownerIds.isEmpty()) {
            return Map.of();
        }
        try {
            List<Map<String, AttributeValue>> keys = ownerIds.stream()
                    .map(id -> Map.of("userId", AttributeValue.fromS(id.toString())))
                    .collect(Collectors.toList());

            BatchGetItemResponse response = dynamoDbClient.batchGetItem(BatchGetItemRequest.builder()
                    .requestItems(Map.of(usersTable, KeysAndAttributes.builder().keys(keys).build()))
                    .build());

            return response.responses().getOrDefault(usersTable, List.of()).stream()
                    .collect(Collectors.toMap(
                            item -> UUID.fromString(item.get("userId").s()),
                            item -> item.containsKey("displayName") ? item.get("displayName").s() : item.get("email").s(),
                            (a, b) -> a
                    ));
        } catch (Exception e) {
            return Map.of();
        }
    }
}
