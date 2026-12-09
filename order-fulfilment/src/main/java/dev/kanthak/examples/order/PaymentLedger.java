package dev.kanthak.examples.order;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Remembers which orders have already been charged. In a real system this is a table with a
 * unique constraint on the order id, written in the same transaction as the payment record;
 * here a map is enough to show the idea.
 */
@Component
public class PaymentLedger {

  private final Map<String, String> paymentsByOrder = new ConcurrentHashMap<>();

  public Optional<String> paymentFor(String orderId) {
    return Optional.ofNullable(paymentsByOrder.get(orderId));
  }

  public void record(String orderId, String paymentId) {
    paymentsByOrder.putIfAbsent(orderId, paymentId);
  }
}
