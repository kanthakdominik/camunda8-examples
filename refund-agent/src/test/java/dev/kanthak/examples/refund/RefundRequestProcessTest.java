package dev.kanthak.examples.refund;

import static io.camunda.process.test.api.CamundaAssert.assertThat;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.process.test.api.CamundaProcessTestContext;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import io.camunda.process.test.api.assertions.UserTaskSelectors;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs the agent loop against a real Camunda 8.10 engine (Camunda Process Test in a
 * Testcontainers container, so Docker must be running). The planner is deterministic, so each
 * test can check exactly which tools the agent used and in which order.
 */
@SpringBootTest
@CamundaSpringProcessTest
class RefundRequestProcessTest {

  @Autowired private CamundaClient client;
  @Autowired private CamundaProcessTestContext processTestContext;

  private ProcessInstanceEvent requestRefund(String requestId, String orderId) {
    return client
        .newCreateInstanceCommand()
        .bpmnProcessId("refund-request")
        .latestVersion()
        .variables(Map.of("requestId", requestId, "orderId", orderId))
        .send()
        .join();
  }

  @Test
  void refundsASmallOrderWithoutAPerson() {
    var request = requestRefund("R-1", "O-1");

    assertThat(request)
        .isCompleted()
        .hasCompletedElementsInOrder("get-order", "check-refund-policy", "issue-refund")
        .hasNotActivatedElements("approve-refund")
        .hasVariable("outcome", "refunded");
  }

  @Test
  void asksAPersonBeforeRefundingALargeOrder() {
    var request = requestRefund("R-2", "O-2");

    assertThat(request).hasActiveElements("approve-refund").hasNotActivatedElements("issue-refund");
    processTestContext.completeUserTask(UserTaskSelectors.byElementId("approve-refund"), Map.of("approved", true));

    assertThat(request)
        .isCompleted()
        .hasCompletedElementsInOrder("check-refund-policy", "approve-refund", "issue-refund")
        .hasVariable("outcome", "refunded");
  }

  @Test
  void stopsWhenTheApproverDeclines() {
    var request = requestRefund("R-3", "O-2");

    assertThat(request).hasActiveElements("approve-refund");
    processTestContext.completeUserTask(UserTaskSelectors.byElementId("approve-refund"), Map.of("approved", false));

    assertThat(request).isCompleted().hasNotActivatedElements("issue-refund").hasVariable("outcome", "rejected");
  }

  @Test
  void rejectsAnOrderOutsideTheRefundPeriod() {
    var request = requestRefund("R-4", "O-3");

    assertThat(request)
        .isCompleted()
        .hasCompletedElements("get-order", "check-refund-policy")
        .hasNotActivatedElements("approve-refund", "issue-refund")
        .hasVariable("outcome", "rejected");
  }
}
