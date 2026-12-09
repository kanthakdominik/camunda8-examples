package dev.kanthak.examples.order;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Stand-in for an external payment provider. It declines every payment above a limit, so
 * that the error path of the process can be tried out without a real provider.
 */
@Component
public class PaymentProvider {

  static final BigDecimal LIMIT = new BigDecimal("10000");

  /** Charges the customer and returns the provider's payment id. */
  public String charge(String orderId, BigDecimal amount) {
    if (amount.compareTo(LIMIT) > 0) {
      throw new PaymentDeclinedException("Amount " + amount + " exceeds the limit of " + LIMIT);
    }
    return "pay-" + UUID.randomUUID();
  }

  public static class PaymentDeclinedException extends RuntimeException {
    public PaymentDeclinedException(String message) {
      super(message);
    }
  }
}
