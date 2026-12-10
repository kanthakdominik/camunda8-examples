# Invoice batch with multi-instance and incidents

A batch of invoices is checked one job per invoice, all at once, and booked when every invoice
is done. The example is small on purpose, because its subject is what happens around the model:
local variables of a parallel multi-instance activity, the output collection, retries with a
growing backoff, and an incident that stops one invoice while the others finish.

![Invoice batch process](docs/invoice-batch.png)

## The process

1. **Check invoice** is a parallel multi-instance service task over `invoices`. Each instance gets
   one element as the local variable `invoice`, and the job sees only that invoice. The
   [InvoiceWorkers](src/main/java/dev/kanthak/examples/invoice/InvoiceWorkers.java) look up the
   supplier's VAT rate in a registry and return `checkedInvoice`. An output mapping keeps it in
   the instance's scope, and the output collection `checkedInvoices` gathers the results in the
   order of the input list.
2. **Book batch** runs once, after all instances have completed, and adds up `batchTotal`.

## Failures and incidents

When the registry does not answer, the worker fails the job with
`CamundaError.jobError(message, variables, retriesLeft, backoff, cause)`: one retry less, and a
backoff of 1 second after the first failure and 2 seconds after the second. After the third
failure no retries are left and the engine raises an incident on that one invoice. The other
invoices complete normally, but the multi-instance activity, and with it the batch, waits until
the incident is resolved.

Resolving it takes two steps, the same in Operate as through the API: give the job new retries,
then resolve the incident. Resolving alone is not enough, because a job without retries would
fail again immediately.

## Tests

[InvoiceBatchProcessTest](src/test/java/dev/kanthak/examples/invoice/InvoiceBatchProcessTest.java):

| Test | What it checks |
| --- | --- |
| `checksEveryInvoiceAndBooksTheBatch` | Three invoices are checked in parallel, three results are collected and the total including VAT is 708.00 |
| `waitsForAnOperatorWhenOneInvoiceRunsOutOfRetries` | With the registry down for one supplier, that invoice becomes an incident and the batch does not reach booking; after the outage ends, the test gives the job a retry, resolves the incident, and the batch completes |

```shell
mvn verify
```

The second test takes longer than the others because it waits through the real backoff.

## Trying it with a local Camunda

Start c8run or the Docker Compose setup, run `mvn spring-boot:run`, and start a batch:

```shell
curl -X POST http://localhost:8080/v2/process-instances \
  -H 'Content-Type: application/json' \
  -d '{"processDefinitionId": "invoice-batch",
       "variables": {"batchId": "B-100", "invoices": [
         {"number": "FV/1", "supplierId": "S-1", "netAmount": 100},
         {"number": "FV/2", "supplierId": "S-2", "netAmount": 200}]}}'
```

A supplier id that the registry does not know (for example `S-9`) makes the worker throw an
ordinary exception, which the Spring Boot starter turns into a failed job with the default retry
handling; in Operate you can then see the incident and its error message.
