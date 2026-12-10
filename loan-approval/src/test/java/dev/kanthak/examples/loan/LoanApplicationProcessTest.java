package dev.kanthak.examples.loan;

import static io.camunda.process.test.api.CamundaAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import io.camunda.process.test.api.CamundaProcessTestContext;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import io.camunda.process.test.api.assertions.UserTaskSelectors;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs the loan application against a real Camunda 8.10 engine (Camunda Process Test in a
 * Testcontainers container, so Docker must be running) with the real workers and the real task
 * listener. The tests act as the credit officer through the Orchestration Cluster API.
 */
@SpringBootTest
@CamundaSpringProcessTest
class LoanApplicationProcessTest {

  @Autowired private CamundaClient client;
  @Autowired private CamundaProcessTestContext processTestContext;

  private ProcessInstanceEvent apply(String applicationId, int amount, int monthlyIncome) {
    return client
        .newCreateInstanceCommand()
        .bpmnProcessId("loan-application")
        .latestVersion()
        .variables(Map.of("applicationId", applicationId, "amount", amount, "monthlyIncome", monthlyIncome))
        .send()
        .join();
  }

  /** Waits until the review task of the instance can be found through the search API. */
  private UserTask reviewTask(ProcessInstanceEvent instance) {
    return await()
        .atMost(Duration.ofSeconds(30))
        .until(
            () ->
                client
                    .newUserTaskSearchRequest()
                    .filter(f -> f.processInstanceKey(instance.getProcessInstanceKey()).elementId("review-application"))
                    .send()
                    .join()
                    .items(),
            items -> !items.isEmpty())
        .getFirst();
  }

  @Test
  void approvesASmallLoanWithoutAPerson() {
    var application = apply("L-1", 20_000, 5_000);

    assertThat(application)
        .isCompleted()
        .hasVariable("creditScore", 750)
        .hasCompletedElements("send-offer", "loan-offered")
        .hasNotActivatedElements("review-application");
  }

  @Test
  void sendsALargeLoanToTheCreditOfficers() {
    var application = apply("L-2", 150_000, 5_000);

    assertThat(application).hasActiveElements("review-application");
    assertThat(UserTaskSelectors.byElementId("review-application"))
        .isCreated()
        .hasCandidateGroup("credit-officers")
        .hasPriority(80);

    processTestContext.completeUserTask(
        UserTaskSelectors.byElementId("review-application"), Map.of("approved", true));

    assertThat(application).isCompleted().hasCompletedElements("send-offer", "loan-offered");
  }

  @Test
  void deniesARejectionWithoutAReason() {
    var application = apply("L-3", 90_000, 4_000);
    var task = reviewTask(application);
    assertThat(task.getPriority()).isEqualTo(50);

    // The completing listener denies the completion: the API answers 409 Conflict with the
    // listener's reason, and the task stays open.
    assertThatThrownBy(
            () ->
                client
                    .newCompleteUserTaskCommand(task.getUserTaskKey())
                    .variables(Map.of("approved", false))
                    .send()
                    .join())
        .hasMessageContaining("409")
        .hasMessageContaining("A rejection needs a reason");
    assertThat(application).hasActiveElements("review-application").hasNotActivatedElements("send-rejection");

    client
        .newCompleteUserTaskCommand(task.getUserTaskKey())
        .variables(Map.of("approved", false, "rejectionReason", "Income too low for the amount"))
        .send()
        .join();

    assertThat(application)
        .isCompleted()
        .hasCompletedElements("send-rejection", "loan-rejected")
        .hasVariable("rejectionReason", "Income too low for the amount");
  }

  @Test
  void remindsTheOfficersAfterADayWithoutClosingTheTask() {
    var application = apply("L-4", 100_000, 3_000);
    assertThat(application).hasActiveElements("review-application");

    processTestContext.increaseTime(Duration.ofHours(25));

    // The timer is non-interrupting: the reminder goes out and the task stays where it was.
    assertThat(application)
        .hasCompletedElements("remind-officers", "reminder-sent")
        .hasActiveElements("review-application");
    var task = reviewTask(application);
    assertThat(task.getState()).isEqualTo(UserTaskState.CREATED);
  }
}
