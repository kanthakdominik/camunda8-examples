# Camunda 8 examples

Small, runnable examples for Camunda 8, written to accompany the Camunda section of
[kanthakdominik.github.io](https://kanthakdominik.github.io/knowledge/camunda/). Each example is a
self-contained Maven project that you can open, run and test on its own. The site explains the
concepts; this repository shows them in code that compiles and passes its tests.

All examples target **Camunda 8.10** with the Camunda Spring Boot starter on **Spring Boot 4.1** and
**Java 21**.

| Example | What it shows |
| --- | --- |
| [order-fulfilment](order-fulfilment/) | Job workers with `@JobWorker`, an idempotent payment worker, a BPMN error for a business outcome, a DMN decision called from a business rule task, message correlation, a timer boundary event with a user task, and tests with Camunda Process Test for every path |
| [travel-booking-saga](travel-booking-saga/) | A saga with BPMN compensation: compensation boundary events and handlers, two business errors that start the undo, compensation throw events with `activityRef` to undo in a fixed order, idempotent bookings and cancellations |
| [loan-approval](loan-approval/) | Camunda user tasks: candidate groups, a priority from a FEEL expression, a completing task listener that denies an incomplete decision, a non-interrupting reminder timer, and tests that act as the person through the API |
| [invoice-batch](invoice-batch/) | A parallel multi-instance service task with local input elements and an output collection, job failures with retries and a growing backoff, and an incident on one instance that the test resolves through the API |
| [support-ticket-connectors](support-ticket-connectors/) | A process built only from out-of-the-box connectors: an inbound webhook that starts it, two REST calls with result expressions, an error expression that turns a 404 into a BPMN error, connector secrets, and tests that run the real connector runtime against WireMock |
| [refund-agent](refund-agent/) | An agent loop in an ad-hoc sub-process: a job worker as the agent that activates tools through the job result and ends the loop with the completion condition, a user task as one of the tools, a pluggable planner in place of a language model, and an `agentLog` that explains every step |

## Running the tests

The tests use [Camunda Process Test](https://docs.camunda.io/docs/apis-tools/testing/getting-started/),
which starts a Camunda engine in a Testcontainers container. With Docker running:

```shell
cd order-fulfilment   # or any other example
mvn verify
```

The first run downloads the `camunda/camunda` image, which takes a few minutes.

## Running against a local Camunda

Each example connects to `http://localhost:8080` without authentication, which is what
[Camunda 8 Run (c8run)](https://docs.camunda.io/docs/self-managed/quickstart/developer-quickstart/c8run/)
and the Docker Compose setup for developers provide. Start one of them, then:

```shell
cd order-fulfilment
mvn spring-boot:run
```

The application deploys its BPMN and DMN files on startup and starts its job workers. How to start
an instance is described in the README of each example.

## License

MIT, see [LICENSE](LICENSE).
