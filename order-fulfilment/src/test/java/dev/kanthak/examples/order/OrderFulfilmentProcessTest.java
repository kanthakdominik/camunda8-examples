package dev.kanthak.examples.order;

import static io.camunda.process.test.api.CamundaAssert.assertThat;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.process.test.api.CamundaProcessTestContext;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import io.camunda.process.test.api.assertions.UserTaskSelectors;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs the process against a real Camunda 8.10 engine started by Camunda Process Test
 * (in a Testcontainers container, so Docker must be running) with the real job workers of the
 * application. Every path of the model has its own test.
 */
@SpringBootTest
@CamundaSpringProcessTest
class OrderFulfilmentProcessTest {

  @Autowired private CamundaClient client;
  @Autowired private CamundaProcessTestContext processTestContext;

  private ProcessInstanceEvent startOrder(String orderId, String country, int total) {
    return client
        .newCreateInstanceCommand()
        .bpmnProcessId("order-fulfilment")
        .latestVersion()
        .variables(Map.of("orderId", orderId, "country", country, "total", total))
        .send()
        .join();
  }

  private void confirmDelivery(String orderId) {
    client
        .newPublishMessageCommand()
        .messageName("delivery-confirmed")
        .correlationKey(orderId)
        .send()
        .join();
  }

  @Test
  void deliversAPaidDomesticOrder() {
    var order = startOrder("A-1001", "PL", 250);

    // The workers run on their own; the instance stops at the receive task.
    assertThat(order)
        .hasCompletedElements("determine-shipping", "charge-payment", "ship-order")
        .hasActiveElements("wait-for-delivery")
        .hasVariable("shippingMethod", "courier-free")
        .hasVariable("trackingId", "TRK-A-1001");

    confirmDelivery("A-1001");

    assertThat(order).isCompleted().hasCompletedElements("order-delivered");
  }

  @Test
  void choosesInternationalShippingOutsidePoland() {
    var order = startOrder("A-1002", "DE", 80);

    assertThat(order)
        .hasActiveElements("wait-for-delivery")
        .hasVariable("shippingMethod", "international");
  }

  @Test
  void cancelsTheOrderWhenThePaymentIsDeclined() {
    var order = startOrder("A-1003", "PL", 25_000);

    assertThat(order)
        .isCompleted()
        .hasCompletedElements("payment-declined", "notify-customer", "order-cancelled")
        .hasNoActiveElements("ship-order");
  }

  @Test
  void asksLogisticsWhenTheDeliveryIsNotConfirmedInTime() {
    var order = startOrder("A-1004", "PL", 120);
    assertThat(order).hasActiveElements("wait-for-delivery");

    // Jump over the 14 days of the timer instead of waiting for them.
    processTestContext.increaseTime(Duration.ofDays(15));

    assertThat(order).hasActiveElements("check-delivery");
    processTestContext.completeUserTask(UserTaskSelectors.byElementId("check-delivery"));

    assertThat(order).isCompleted().hasCompletedElements("delivery-checked");
  }
}
