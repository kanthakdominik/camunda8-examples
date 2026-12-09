# Order fulfilment

An order process with the parts that almost every real Camunda 8 project has: a decision, job
workers, a business error, a message from outside and a timeout that hands the case to a person.

![Order fulfilment process](docs/order-fulfilment.png)

## The process

1. **Determine shipping method.** A business rule task calls the DMN decision `shipping-method`
   ([shipping-method.dmn](src/main/resources/shipping-method.dmn)). Domestic orders from 200 ship
   free by courier, other domestic orders by paid courier, everything else internationally. The
   result is stored in `shippingMethod`.
2. **Charge payment.** The [PaymentWorker](src/main/java/dev/kanthak/examples/order/PaymentWorker.java)
   charges the customer. It checks a ledger first, so a job that is delivered twice does not charge
   twice. A declined payment is thrown as the BPMN error `PAYMENT_DECLINED`, which the boundary
   event catches: the customer is informed and the order ends as cancelled.
3. **Ship order.** The [ShippingWorker](src/main/java/dev/kanthak/examples/order/ShippingWorker.java)
   books the shipment and returns a `trackingId`.
4. **Wait for delivery confirmation.** A receive task waits for the message `delivery-confirmed`
   with the order id as the correlation key. If it does not arrive within 14 days, a timer
   boundary event moves the case to the user task *Check delivery with carrier* for the
   `logistics` group.

## Tests

[OrderFulfilmentProcessTest](src/test/java/dev/kanthak/examples/order/OrderFulfilmentProcessTest.java)
runs every path of the model against a real engine with the real workers: the happy path, the
international shipping rule, the declined payment and the timeout, where the test moves the
engine clock forward by 15 days instead of waiting.
[PaymentWorkerTest](src/test/java/dev/kanthak/examples/order/PaymentWorkerTest.java) tests the
idempotency of the payment worker without an engine.

```shell
mvn verify
```

While the engine container starts, its log shows a few `Expected to handle request, but an
unexpected error occurred` lines; they come from requests that arrive before the partition is
ready and do not affect the tests.

## Trying it with a local Camunda

Start c8run or the Docker Compose setup, run `mvn spring-boot:run`, and start an instance with
the REST API:

```shell
curl -X POST http://localhost:8080/v2/process-instances \
  -H 'Content-Type: application/json' \
  -d '{"processDefinitionId": "order-fulfilment",
       "variables": {"orderId": "A-1001", "country": "PL", "total": 250}}'
```

The instance stops at *Wait for delivery confirmation*, which you can see in Operate at
`http://localhost:8080/operate`. Confirm the delivery with a message:

```shell
curl -X POST http://localhost:8080/v2/messages/publication \
  -H 'Content-Type: application/json' \
  -d '{"name": "delivery-confirmed", "correlationKey": "A-1001"}'
```

Use a `total` above 10000 to see the declined payment path.

## Where it is explained

- [Development](https://kanthakdominik.github.io/knowledge/camunda/camunda-8/development/): job workers and the Spring Boot starter
- [Errors and reliability](https://kanthakdominik.github.io/knowledge/camunda/camunda-8/reliability/): BPMN errors, retries and idempotency
- [Testing](https://kanthakdominik.github.io/knowledge/camunda/camunda-8/testing/): Camunda Process Test
- [DMN](https://kanthakdominik.github.io/knowledge/camunda/dmn/): decision tables and hit policies
