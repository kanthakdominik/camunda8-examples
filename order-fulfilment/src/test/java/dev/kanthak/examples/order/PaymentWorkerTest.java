package dev.kanthak.examples.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.camunda.client.exception.BpmnError;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Plain unit test of the worker: no engine is needed to test its logic. */
class PaymentWorkerTest {

  private final AtomicInteger charges = new AtomicInteger();

  private final PaymentProvider countingProvider =
      new PaymentProvider() {
        @Override
        public String charge(String orderId, BigDecimal amount) {
          charges.incrementAndGet();
          return super.charge(orderId, amount);
        }
      };

  private final PaymentWorker worker = new PaymentWorker(countingProvider, new PaymentLedger());

  @Test
  void chargesOnlyOnceWhenTheSameJobIsDeliveredTwice() {
    var first = worker.chargePayment("A-2001", new BigDecimal("99.90"));
    var second = worker.chargePayment("A-2001", new BigDecimal("99.90"));

    assertThat(charges).hasValue(1);
    assertThat(second).isEqualTo(first);
  }

  @Test
  void reportsADeclinedPaymentAsABpmnError() {
    assertThatThrownBy(() -> worker.chargePayment("A-2002", new BigDecimal("20000")))
        .isInstanceOf(BpmnError.class)
        .extracting("errorCode")
        .isEqualTo("PAYMENT_DECLINED");
  }
}
