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

## Running the tests

The tests use [Camunda Process Test](https://docs.camunda.io/docs/apis-tools/testing/getting-started/),
which starts a Camunda engine in a Testcontainers container. With Docker running:

```shell
cd order-fulfilment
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
