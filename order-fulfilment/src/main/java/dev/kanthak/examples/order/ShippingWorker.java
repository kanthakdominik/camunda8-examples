package dev.kanthak.examples.order;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Books the shipment with the shipping method chosen by the decision table. */
@Component
public class ShippingWorker {

  private static final Logger log = LoggerFactory.getLogger(ShippingWorker.class);

  @JobWorker(type = "ship-order")
  public Map<String, Object> shipOrder(@Variable String orderId, @Variable String shippingMethod) {
    // The tracking id is derived from the order id, so a repeated job books nothing new.
    String trackingId = "TRK-" + orderId;
    log.info("Order {} handed over for {} shipping, tracking id {}", orderId, shippingMethod, trackingId);
    return Map.of("trackingId", trackingId);
  }
}
