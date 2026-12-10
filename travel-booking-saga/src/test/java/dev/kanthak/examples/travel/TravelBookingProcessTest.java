package dev.kanthak.examples.travel;

import static io.camunda.process.test.api.CamundaAssert.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.response.ProcessInstanceEvent;
import io.camunda.process.test.api.CamundaSpringProcessTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Runs the saga against a real Camunda 8.10 engine (Camunda Process Test in a Testcontainers
 * container, so Docker must be running) with the real workers. Each test checks both the path
 * through the model and the state left behind in the booking systems.
 */
@SpringBootTest
@CamundaSpringProcessTest
class TravelBookingProcessTest {

  @Autowired private CamundaClient client;
  @Autowired private TravelProviders providers;

  private ProcessInstanceEvent requestTrip(String tripId, int passengers, int price) {
    return client
        .newCreateInstanceCommand()
        .bpmnProcessId("travel-booking")
        .latestVersion()
        .variables(Map.of("tripId", tripId, "passengers", passengers, "price", price))
        .send()
        .join();
  }

  @Test
  void booksTheWholeTrip() {
    var trip = requestTrip("T-1", 2, 1800);

    assertThat(trip)
        .isCompleted()
        .hasCompletedElements("book-hotel", "book-flight", "charge-card", "trip-booked")
        .hasNotActivatedElements("cancel-hotel", "cancel-flight");
    assertThat(providers.hasHotel("T-1")).isTrue();
    assertThat(providers.hasFlight("T-1")).isTrue();
  }

  @Test
  void cancelsOnlyTheHotelWhenTheFlightIsFull() {
    var trip = requestTrip("T-2", 12, 4000);

    // The flight never completed, so it has nothing to compensate; only the hotel is undone.
    assertThat(trip)
        .isCompleted()
        .hasCompletedElements("no-seats", "cancel-hotel", "trip-not-booked")
        .hasNotActivatedElements("cancel-flight", "charge-card")
        .hasVariable("failureReason", "12 passengers, only 9 seats left");
    assertThat(providers.hasHotel("T-2")).isFalse();
  }

  @Test
  void cancelsFlightThenHotelWhenThePaymentFails() {
    var trip = requestTrip("T-3", 2, 9000);

    assertThat(trip)
        .isCompleted()
        .hasCompletedElements("payment-failed", "trip-not-booked")
        .hasCompletedElements("cancel-flight", "undo-flight", "cancel-hotel", "undo-hotel")
        .hasCompletedElementsInOrder("cancel-flight", "cancel-hotel");
    assertThat(providers.hasHotel("T-3")).isFalse();
    assertThat(providers.hasFlight("T-3")).isFalse();
    assertThat(providers.cancellations()).containsSubsequence("FLIGHT-T-3", "HOTEL-T-3");
  }
}
