package dev.kanthak.examples.travel;

import dev.kanthak.examples.travel.TravelProviders.CardDeclinedException;
import dev.kanthak.examples.travel.TravelProviders.NoSeatsException;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import java.math.BigDecimal;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The forward steps of the saga: book the hotel, book the flight, charge the card.
 *
 * <p>A full flight and a declined card are business outcomes, so they are reported as BPMN
 * errors. The process catches them and starts the compensation. A technical failure (an
 * exception of any other type) fails the job instead, and the engine retries it.
 */
@Component
public class BookingWorkers {

  private static final Logger log = LoggerFactory.getLogger(BookingWorkers.class);

  private final TravelProviders providers;

  public BookingWorkers(TravelProviders providers) {
    this.providers = providers;
  }

  @JobWorker(type = "book-hotel")
  public Map<String, Object> bookHotel(@Variable String tripId) {
    String bookingId = providers.bookHotel(tripId);
    log.info("Hotel booked for trip {} ({})", tripId, bookingId);
    return Map.of("hotelBookingId", bookingId);
  }

  @JobWorker(type = "book-flight")
  public Map<String, Object> bookFlight(@Variable String tripId, @Variable int passengers) {
    try {
      String bookingId = providers.bookFlight(tripId, passengers);
      log.info("Flight booked for trip {} ({})", tripId, bookingId);
      return Map.of("flightBookingId", bookingId);
    } catch (NoSeatsException e) {
      throw CamundaError.bpmnError("NO_SEATS", e.getMessage(), Map.of("failureReason", e.getMessage()));
    }
  }

  @JobWorker(type = "charge-card")
  public Map<String, Object> chargeCard(@Variable String tripId, @Variable BigDecimal price) {
    try {
      String paymentId = providers.chargeCard(tripId, price);
      log.info("Charged {} for trip {}", price, tripId);
      return Map.of("paymentId", paymentId);
    } catch (CardDeclinedException e) {
      throw CamundaError.bpmnError("PAYMENT_FAILED", e.getMessage(), Map.of("failureReason", e.getMessage()));
    }
  }

  @JobWorker(type = "notify-traveller")
  public void notifyTraveller(@Variable String tripId, @Variable String failureReason) {
    log.info("Trip {} was not booked: {}", tripId, failureReason);
  }
}
