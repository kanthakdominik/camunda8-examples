package dev.kanthak.examples.travel;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

/**
 * Stand-in for the hotel, airline and card systems. It keeps bookings in memory and records every
 * cancellation, so that the tests can check what was undone and in which order.
 *
 * <p>Bookings use the trip id as their reference. Booking the same trip twice returns the
 * existing booking and cancelling a booking that is already cancelled does nothing, which makes
 * both operations safe to repeat when a job is delivered more than once.
 */
@Component
public class TravelProviders {

  /** A flight has this many free seats; a larger group gets the NO_SEATS business error. */
  static final int FREE_SEATS = 9;

  /** The card is declined above this amount. */
  static final BigDecimal CARD_LIMIT = new BigDecimal("5000");

  private final Map<String, String> hotels = new ConcurrentHashMap<>();
  private final Map<String, String> flights = new ConcurrentHashMap<>();
  private final List<String> cancellations = new CopyOnWriteArrayList<>();

  public String bookHotel(String tripId) {
    return hotels.computeIfAbsent(tripId, id -> "HOTEL-" + id);
  }

  public String bookFlight(String tripId, int passengers) {
    if (passengers > FREE_SEATS) {
      throw new NoSeatsException(passengers + " passengers, only " + FREE_SEATS + " seats left");
    }
    return flights.computeIfAbsent(tripId, id -> "FLIGHT-" + id);
  }

  public String chargeCard(String tripId, BigDecimal amount) {
    if (amount.compareTo(CARD_LIMIT) > 0) {
      throw new CardDeclinedException("Amount " + amount + " exceeds the card limit of " + CARD_LIMIT);
    }
    return "PAY-" + tripId;
  }

  public void cancelHotel(String bookingId) {
    if (hotels.values().remove(bookingId)) {
      cancellations.add(bookingId);
    }
  }

  public void cancelFlight(String bookingId) {
    if (flights.values().remove(bookingId)) {
      cancellations.add(bookingId);
    }
  }

  public boolean hasHotel(String tripId) {
    return hotels.containsKey(tripId);
  }

  public boolean hasFlight(String tripId) {
    return flights.containsKey(tripId);
  }

  /** Every booking that was cancelled, in the order of cancellation. */
  public List<String> cancellations() {
    return List.copyOf(cancellations);
  }

  public static class NoSeatsException extends RuntimeException {
    public NoSeatsException(String message) {
      super(message);
    }
  }

  public static class CardDeclinedException extends RuntimeException {
    public CardDeclinedException(String message) {
      super(message);
    }
  }
}
