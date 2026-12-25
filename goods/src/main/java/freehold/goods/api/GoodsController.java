package freehold.goods.api;

import freehold.goods.api.ReserveRequest;
import freehold.goods.api.ReserveResponse;
import freehold.goods.event.BuyEvent;
import freehold.goods.event.BuyEventRepository;
import freehold.goods.service.GoodsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping
public class GoodsController {
    private final GoodsService goodsService;
    private final BuyEventRepository buyEventRepository;

    @GetMapping("/{id}")
    public ResponseEntity<GoodsDto> getGoods(@PathVariable UUID id) {
        return new ResponseEntity<>(goodsService.getGoods(id), HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<Page<GoodsDto>> getAllGoods(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size, @RequestParam(defaultValue = "createdAt") String sort, @RequestParam(defaultValue = "desc") String direction, @RequestParam(required = false) String search) {
        if (hasRole(jwt, "ADMIN")) {
            return new ResponseEntity<>(goodsService.searchAll(search, page, size, sort, direction), HttpStatus.OK);
        }

        UUID ownerId = UUID.fromString(jwt.getSubject());
        return new ResponseEntity<>(goodsService.searchByOwner(ownerId, search, page, size, sort, direction), HttpStatus.OK);
    }

    @PostMapping
    public ResponseEntity<GoodsDto> createGoods(@RequestBody CreateGoodsRequest request, @AuthenticationPrincipal Jwt jwt) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        GoodsDto created = goodsService.createGoods(request, ownerId);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<GoodsDto> updateGoods(@PathVariable UUID id, @RequestBody CreateGoodsRequest request, @AuthenticationPrincipal Jwt jwt) {
        GoodsDto updated = goodsService.updateGoods(id, request, jwt.getSubject(), hasRole(jwt, "ADMIN"));
        return new ResponseEntity<>(updated, HttpStatus.OK);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteGoods(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        goodsService.deleteGoods(id, jwt.getSubject(), hasRole(jwt, "ADMIN"));
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PostMapping("/reserve")
    public ResponseEntity<ReserveResponse> reserve(@RequestBody ReserveRequest request) {
        ReserveResponse response = goodsService.reserve(request);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @PostMapping("/restore")
    public ResponseEntity<Void> restore(@RequestBody ReserveRequest request) {
        goodsService.restore(request);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @PutMapping("/{id}/produce/{amount}")
    public ResponseEntity<String> produce(@PathVariable UUID id, @PathVariable int amount, @AuthenticationPrincipal Jwt jwt) {
        if (amount > 0) {
            goodsService.produce(id, amount, jwt.getSubject(), hasRole(jwt, "ADMIN"));
            return new ResponseEntity<>("Quantity has been changed by: " + amount, HttpStatus.OK);
        } else {
            return new ResponseEntity<>("Nothing changed", HttpStatus.OK);
        }
    }

    @GetMapping("/events/{landownerId}")
    public ResponseEntity<List<BuyEvent>> getEvents(@PathVariable String landownerId) {
        return new ResponseEntity<>(buyEventRepository.findByLandownerId(landownerId), HttpStatus.OK);
    }


    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/events")
    public ResponseEntity<List<BuyEvent>> getEventsByDate(@RequestParam String date) {
        return new ResponseEntity<>(buyEventRepository.findByDate(date), HttpStatus.OK);
    }

    @PutMapping("/{id}/sell/{amount}")
    public ResponseEntity<GoodsDto> sell(@PathVariable UUID id, @PathVariable int amount, @AuthenticationPrincipal Jwt jwt) {
        GoodsDto result = goodsService.sell(id, amount, jwt.getSubject(), hasRole(jwt, "ADMIN"));
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    @PutMapping("/{id}/supply/{amount}")
    public ResponseEntity<Optional<GoodsDto>> supply(@PathVariable UUID id, @PathVariable int amount, @AuthenticationPrincipal Jwt jwt) {
        Optional<GoodsDto> goodsDto = goodsService.supply(id, amount, jwt.getSubject(), hasRole(jwt, "ADMIN"));
        if (goodsDto.isPresent()) {
            return new ResponseEntity<>(goodsDto, HttpStatus.OK);
        } else {
            return new ResponseEntity<>(goodsDto, HttpStatus.NO_CONTENT);
        }
    }

    private boolean hasRole(Jwt jwt, String role) {
        var groups = jwt.getClaimAsStringList("cognito:groups");
        return groups != null && groups.contains(role);
    }
}
