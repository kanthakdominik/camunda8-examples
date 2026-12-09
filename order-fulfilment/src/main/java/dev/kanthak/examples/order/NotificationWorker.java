package dev.kanthak.examples.order;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Tells the customer that the payment was declined. A real version would send an e-mail. */
@Component
public class NotificationWorker {

  private static final Logger log = LoggerFactory.getLogger(NotificationWorker.class);

  @JobWorker(type = "notify-customer")
  public void notifyCustomer(@Variable String orderId, @Variable String declineReason) {
    log.info("Order {} cancelled, customer informed: {}", orderId, declineReason);
  }
}
