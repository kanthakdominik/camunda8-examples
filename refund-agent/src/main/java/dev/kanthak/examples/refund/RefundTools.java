package dev.kanthak.examples.refund;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * The tools the agent can use. Each one is an ordinary job worker for a service task inside the
 * ad-hoc sub-process; it knows nothing about the agent. The orders are an in-memory stand-in for
 * a shop system.
 */
@Component
public class RefundTools {

  static final int REFUND_DAYS = 30;

  private static final Map<String, Map<String, Object>> ORDERS =
      Map.of(
          "O-1", Map.of("orderId", "O-1", "amount", 80, "purchasedDaysAgo", 10),
          "O-2", Map.of("orderId", "O-2", "amount", 900, "purchasedDaysAgo", 5),
          "O-3", Map.of("orderId", "O-3", "amount", 50, "purchasedDaysAgo", 60));

  @JobWorker(type = "get-order")
  public Map<String, Object> getOrder(@Variable String orderId) {
    var order = ORDERS.get(orderId);
    if (order == null) {
      throw new IllegalArgumentException("Unknown order " + orderId);
    }
    return Map.of("order", order);
  }

  @JobWorker(type = "check-refund-policy")
  public Map<String, Object> checkPolicy(@Variable Map<String, Object> order) {
    int daysAgo = ((Number) order.get("purchasedDaysAgo")).intValue();
    boolean eligible = daysAgo <= REFUND_DAYS;
    String reason = eligible ? "bought " + daysAgo + " days ago" : "bought more than " + REFUND_DAYS + " days ago";
    return Map.of("policy", Map.of("eligible", eligible, "reason", reason));
  }

  @JobWorker(type = "issue-refund")
  public Map<String, Object> issueRefund(@Variable Map<String, Object> order) {
    BigDecimal amount = new BigDecimal(order.get("amount").toString());
    return Map.of("refundId", "RF-" + order.get("orderId") + "-" + LocalDate.now(), "refundedAmount", amount);
  }
}
