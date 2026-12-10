package dev.kanthak.examples.ticket;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static io.camunda.process.test.api.CamundaAssert.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import io.camunda.client.CamundaClient;
import io.camunda.process.test.api.CamundaProcessTestContext;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import io.camunda.process.test.api.assertions.ProcessInstanceSelectors;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.Testcontainers;

/**
 * Runs the process with the real connector runtime: Camunda Process Test starts the engine and
 * the connectors bundle in Testcontainers (Docker must be running). WireMock plays the CRM and
 * the helpdesk on port 9999 of the test machine, which the connectors container reaches through
 * host.testcontainers.internal. Each test sends the webhook request itself, as an external
 * system would.
 */
@SpringBootTest
@CamundaSpringProcessTest
@WireMockTest(httpPort = 9999)
class SupportTicketProcessTest {

  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @Autowired private CamundaClient client;
  @Autowired private CamundaProcessTestContext processTestContext;

  @BeforeAll
  static void exposeWireMock() {
    Testcontainers.exposeHostPorts(9999);
  }

  /**
   * Sends the ticket to the webhook. The inbound connector opens its endpoint shortly after the
   * process is deployed, so the request is repeated until the endpoint answers 200.
   */
  private void sendTicket(String json) {
    URI webhook = URI.create(processTestContext.getConnectorsAddress() + "/inbound/support-ticket");
    HttpRequest request =
        HttpRequest.newBuilder(webhook)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofSeconds(1))
        .until(() -> HTTP.send(request, HttpResponse.BodyHandlers.ofString()).statusCode() == 200);
  }

  @Test
  void createsAHighPriorityTicketForAGoldCustomer() {
    stubFor(get("/crm/customers/C-7").willReturn(okJson("{\"name\": \"Acme\", \"tier\": \"gold\"}")));
    stubFor(post("/helpdesk/tickets").willReturn(okJson("{\"id\": \"HD-501\"}")));

    sendTicket("{\"customerId\": \"C-7\", \"subject\": \"Invoice missing\"}");

    assertThat(ProcessInstanceSelectors.byProcessId("support-ticket"))
        .isCompleted()
        .hasCompletedElements("look-up-customer", "create-ticket", "ticket-created")
        .hasVariable("customerTier", "gold")
        .hasVariable("ticketId", "HD-501");
    verify(
        postRequestedFor(urlEqualTo("/helpdesk/tickets"))
            .withRequestBody(
                equalToJson("{\"customer\": \"Acme\", \"subject\": \"Invoice missing\", \"priority\": \"high\"}")));
  }

  @Test
  void ignoresATicketFromAnUnknownCustomer() {
    stubFor(get("/crm/customers/C-404").willReturn(aResponse().withStatus(404)));

    sendTicket("{\"customerId\": \"C-404\", \"subject\": \"Hello\"}");

    // The error expression turns the 404 into the BPMN error CUSTOMER_UNKNOWN.
    assertThat(ProcessInstanceSelectors.byProcessId("support-ticket"))
        .isCompleted()
        .hasCompletedElements("customer-unknown", "ticket-ignored")
        .hasNotActivatedElements("create-ticket");
  }
}
