package dev.kanthak.examples.travel;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The compensation handlers of the saga. The engine creates these jobs only for bookings that
 * completed, and it gives the handler the variables of the process, so the booking id written by
 * the forward step is available here.
 *
 * <p>A compensation handler must not give up: if cancelling fails, the job is retried and, when
 * the retries run out, becomes an incident that an operator resolves. That is why these tasks
 * have more retries in the model than the forward steps.
 */
@Component
public class CompensationWorkers {

  private static final Logger log = LoggerFactory.getLogger(CompensationWorkers.class);

  private final TravelProviders providers;

  public CompensationWorkers(TravelProviders providers) {
    this.providers = providers;
  }

  @JobWorker(type = "cancel-flight")
  public void cancelFlight(@Variable String flightBookingId) {
    providers.cancelFlight(flightBookingId);
    log.info("Flight {} cancelled", flightBookingId);
  }

  @JobWorker(type = "cancel-hotel")
  public void cancelHotel(@Variable String hotelBookingId) {
    providers.cancelHotel(hotelBookingId);
    log.info("Hotel {} cancelled", hotelBookingId);
  }
}
