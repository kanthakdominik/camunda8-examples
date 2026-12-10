package dev.kanthak.examples.invoice;

import static io.camunda.process.test.api.CamundaAssert.assertThat;
import static org.awaitility.Awaitility.await;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.client.api.search.response.Incident;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs the invoice batch against a real Camunda 8.10 engine (Camunda Process Test in a
 * Testcontainers container, so Docker must be running) with the real workers. The second test
 * plays the operator who resolves an incident through the API, as one would in Operate.
 */
@SpringBootTest
@CamundaSpringProcessTest
class InvoiceBatchProcessTest {

  @Autowired private CamundaClient client;
  @Autowired private SupplierRegistry registry;

  private static final List<Map<String, Object>> INVOICES =
      List.of(
          Map.of("number", "FV/1", "supplierId", "S-1", "netAmount", 100),
          Map.of("number", "FV/2", "supplierId", "S-2", "netAmount", 200),
          Map.of("number", "FV/3", "supplierId", "S-3", "netAmount", 300));

  @AfterEach
  void endOutages() {
    registry.endOutage("S-3");
  }

  private ProcessInstanceEvent startBatch(String batchId) {
    return client
        .newCreateInstanceCommand()
        .bpmnProcessId("invoice-batch")
        .latestVersion()
        .variables(Map.of("batchId", batchId, "invoices", INVOICES))
        .send()
        .join();
  }

  @Test
  void checksEveryInvoiceAndBooksTheBatch() {
    var batch = startBatch("B-1");

    // 100 + 23% VAT, 200 + 8%, 300 + 23%
    assertThat(batch)
        .isCompleted()
        .hasCompletedElements("check-invoice", "book-batch", "batch-booked")
        .hasVariableSatisfies("checkedInvoices", List.class, list -> Assertions.assertThat(list).hasSize(3))
        .hasVariable("batchTotal", new BigDecimal("708.00"));
  }

  @Test
  void waitsForAnOperatorWhenOneInvoiceRunsOutOfRetries() {
    registry.startOutage("S-3");
    var batch = startBatch("B-2");

    // Invoice FV/3 fails three times (with 1 s and 2 s backoff in between) and becomes an
    // incident. The batch does not move on to booking while one invoice is unresolved.
    assertThat(batch).hasActiveIncidents().hasActiveElements("check-invoice").hasNotActivatedElements("book-batch");

    Incident incident =
        await()
            .atMost(Duration.ofSeconds(30))
            .until(
                () ->
                    client
                        .newIncidentSearchRequest()
                        .filter(f -> f.processInstanceKey(batch.getProcessInstanceKey()))
                        .send()
                        .join()
                        .items(),
                items -> !items.isEmpty())
            .getFirst();

    // The operator's fix: the registry is back, the job gets a retry, the incident is resolved.
    registry.endOutage("S-3");
    client.newUpdateRetriesCommand(incident.getJobKey()).retries(1).send().join();
    client.newResolveIncidentCommand(incident.getIncidentKey()).send().join();

    assertThat(batch).isCompleted().hasNoActiveIncidents().hasVariable("batchTotal", new BigDecimal("708.00"));
  }
}
