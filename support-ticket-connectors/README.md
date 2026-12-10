# Support ticket with connectors

A process with no Java code in it. A webhook starts it, one REST call looks the customer up in a
CRM, another creates a ticket in a helpdesk, and a 404 from the CRM becomes a BPMN error. All
three tasks are out-of-the-box connectors, executed by the connector runtime that runs next to
the orchestration cluster. The Spring Boot application only deploys the model.

![Support ticket process](docs/support-ticket.png)

## The process

1. **Ticket received by webhook.** An inbound webhook connector (`io.camunda:webhook:1`) on the
   start event. The connector runtime opens `POST /inbound/support-ticket` and starts an instance
   for every request. The result expression picks `customerId` and `subject` out of
   `request.body`, so the rest of the request does not end up in the process.
2. **Look up customer.** The REST connector (`io.camunda:http-json:1`) calls
   `GET {CRM_URL}/customers/{customerId}`. The result expression keeps only `customerName` and
   `customerTier` from the response. The error expression turns a 404 into the BPMN error
   `CUSTOMER_UNKNOWN`, which the boundary event catches; any other failure is retried and then
   becomes an incident.
3. **Create helpdesk ticket.** A second REST call, `POST {HELPDESK_URL}/tickets`, with a body
   built in FEEL. Gold customers get priority `high`.

The base URLs are connector secrets (`{{secrets.CRM_URL}}`, `{{secrets.HELPDESK_URL}}`), so the
model stays the same in every environment.

## Two things learned while building it

The error expression is evaluated against the connector's result and the `error` object, not
against the process variables. A message such as `"No customer " + customerId` makes the whole
expression fail, and a failed error expression does not count as a retry: the job goes straight
to an incident (`JOB_NO_RETRIES`). Keep error expressions to the data in `error`.

The inputs of the REST connector are ordinary input mappings with fixed names (`method`, `url`,
`headers`, `body`, `authentication.type` and the timeouts). A process variable with one of those
names would be overwritten inside the task, so avoid them in the process.

## Tests

[SupportTicketProcessTest](src/test/java/dev/kanthak/examples/ticket/SupportTicketProcessTest.java)
runs the real connector runtime: with `camunda.process-test.connectors-enabled: true`, Camunda
Process Test starts the connectors bundle next to the engine. WireMock plays the CRM and the
helpdesk on port 9999 of the test machine, which the connectors container reaches as
`host.testcontainers.internal` (see [application.yaml](src/test/resources/application.yaml)).
Each test sends the webhook request itself and repeats it until the inbound endpoint is open.

| Test | What it checks |
| --- | --- |
| `createsAHighPriorityTicketForAGoldCustomer` | The instance completes, the ticket id comes back from the helpdesk, and the helpdesk received priority `high` |
| `ignoresATicketFromAnUnknownCustomer` | The CRM answers 404, the error expression throws `CUSTOMER_UNKNOWN`, and no ticket is created |

```shell
mvn verify
```

The first run also downloads the `camunda/connectors-bundle` image, which is large.

## Trying it with a local Camunda

c8run starts a connector runtime as well. Give it the secrets `CRM_URL` and `HELPDESK_URL` as
described in the Camunda documentation on
[connector secrets](https://docs.camunda.io/docs/self-managed/components/connectors/connectors-configuration/)
(since 8.9 the environment variable provider expects the prefix `SECRET_` by default), point
them at any two HTTP endpoints, run `mvn spring-boot:run` to deploy, and send a ticket to the
inbound endpoint of the connector runtime, `/inbound/support-ticket`:

```shell
curl -X POST http://localhost:<connectors-port>/inbound/support-ticket \
  -H 'Content-Type: application/json' \
  -d '{"customerId": "C-7", "subject": "Invoice missing"}'
```
