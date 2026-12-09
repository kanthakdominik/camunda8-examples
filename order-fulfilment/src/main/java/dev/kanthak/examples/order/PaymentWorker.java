package dev.kanthak.examples.order;

import dev.kanthak.examples.order.PaymentProvider.PaymentDeclinedException;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import java.math.BigDecimal;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Charges the customer for an order.
 *
 * <p>Two things are worth noticing. First, the worker is idempotent: a job can be delivered more
 * than once (after a timeout, a lost response or a broker fail-over), so the worker checks the
 * ledger before it charges and returns the existing payment if the order was already paid.
 * Second, a declined payment is a business outcome, not a technical failure, so it is reported as
 * a BPMN error that the process catches. Any other exception fails the job and is retried.
 */
@Component
public class PaymentWorker {

  private static final Logger log = LoggerFactory.getLogger(PaymentWorker.class);

  private final PaymentProvider provider;
  private final PaymentLedger ledger;

  public PaymentWorker(PaymentProvider provider, PaymentLedger ledger) {
    this.provider = provider;
    this.ledger = ledger;
  }

  @JobWorker(type = "charge-payment")
  public Map<String, Object> chargePayment(@Variable String orderId, @Variable BigDecimal total) {
    var existing = ledger.paymentFor(orderId);
    if (existing.isPresent()) {
      log.info("Order {} was already charged ({}), skipping", orderId, existing.get());
      return Map.of("paymentId", existing.get());
    }
    try {
      String paymentId = provider.charge(orderId, total);
      ledger.record(orderId, paymentId);
      log.info("Charged {} for order {} ({})", total, orderId, paymentId);
      return Map.of("paymentId", paymentId);
    } catch (PaymentDeclinedException e) {
      throw CamundaError.bpmnError("PAYMENT_DECLINED", e.getMessage(), Map.of("declineReason", e.getMessage()));
    }
  }
}
