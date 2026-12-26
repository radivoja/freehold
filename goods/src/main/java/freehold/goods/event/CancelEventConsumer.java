package freehold.goods.event;

import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CancelEventConsumer {

    private final BuyEventRepository buyEventRepository;

    private static final String QUEUE_NAME = "order-cancelled-events";

    @SqsListener(QUEUE_NAME)
    public void onOrderCancelled(CancelEvent event) {

        buyEventRepository.markCancelled(event);

        log.info("Received cancel event: {}", event);
    }
}
