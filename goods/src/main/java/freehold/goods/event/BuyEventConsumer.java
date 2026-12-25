package freehold.goods.event;

import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import lombok.RequiredArgsConstructor;

@Slf4j
@Component
@RequiredArgsConstructor
public class BuyEventConsumer {

    private final BuyEventRepository buyEventRepository;

    private static final String QUEUE_NAME = "order-events";

    @SqsListener(QUEUE_NAME)
    public void consume(BuyEvent event) {

        buyEventRepository.save(event);
        
        log.info("Received buy event: {}", event);
    }
}
