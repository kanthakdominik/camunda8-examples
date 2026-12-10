# Travel booking saga

A saga in BPMN: a trip is booked in three systems, and when a later step fails, the steps that
already succeeded are undone with compensation. Compensation events are supported by Camunda 8
since version 8.5.

![Travel booking process](docs/travel-booking.png)

## The process

1. **Book hotel** and **Book flight.** Each booking has a compensation boundary event linked to
   its compensation handler (*Cancel hotel*, *Cancel flight*). The handler is not part of the
   normal flow; the engine runs it only when compensation is triggered, and only if the booking
   it belongs to has completed.
2. **Charge card.** The last step of the saga.
3. **Two business errors.** A full flight (`NO_SEATS`) and a declined card (`PAYMENT_FAILED`)
   are thrown by the workers as BPMN errors. Both lead to the same error path. The variables of
   a BPMN error are local to the catch event, so each boundary event maps `failureReason` to the
   process with an output mapping.
4. **Undo in a fixed order.** *Undo flight* and *Undo hotel* are compensation throw events, each
   naming one activity with `activityRef`. Camunda 8 starts all handlers of a scope at once and in
   no particular order, so two events in sequence are the way to cancel the flight before the
   hotel. Each throw event waits until its handler has finished. When the flight was never booked,
   *Undo flight* has nothing to do and simply passes.

## The code

[BookingWorkers](src/main/java/dev/kanthak/examples/travel/BookingWorkers.java) contains the
forward steps and turns the two business outcomes into BPMN errors.
[CompensationWorkers](src/main/java/dev/kanthak/examples/travel/CompensationWorkers.java) contains
the handlers; they read the booking ids that the forward steps wrote to the process.
[TravelProviders](src/main/java/dev/kanthak/examples/travel/TravelProviders.java) stands in for the
external systems. Bookings use the trip id as their reference and cancelling twice does nothing,
so every step is safe to repeat when a job is delivered more than once, which is a requirement
for any saga step.

A note from building this example: a `compensateEventDefinition` needs an `id` attribute. Camunda
Modeler always writes one, but a hand-written model without it is rejected at deployment with a
`NullPointerException` message that does not point to the cause.

## Tests

[TravelBookingProcessTest](src/test/java/dev/kanthak/examples/travel/TravelBookingProcessTest.java)
runs three paths against a real engine with the real workers and checks the booking systems
afterwards:

| Test | What happens |
| --- | --- |
| `booksTheWholeTrip` | All three steps succeed, nothing is compensated |
| `cancelsOnlyTheHotelWhenTheFlightIsFull` | The flight fails with `NO_SEATS`; only the hotel is cancelled, because the flight never completed |
| `cancelsFlightThenHotelWhenThePaymentFails` | The card is declined; the flight is cancelled first, then the hotel |

```shell
mvn verify
```

## Trying it with a local Camunda

Start c8run or the Docker Compose setup, run `mvn spring-boot:run`, and start an instance with
the REST API. A price above 5000 declines the card, more than 9 passengers fills the flight:

```shell
curl -X POST http://localhost:8080/v2/process-instances \
  -H 'Content-Type: application/json' \
  -d '{"processDefinitionId": "travel-booking",
       "variables": {"tripId": "T-100", "passengers": 2, "price": 9000}}'
```

In Operate, the finished instance shows the error path with both compensation handlers.
