# Loan approval with user tasks

A loan application in which a person decides when the automatic scoring is not enough. It shows
Camunda user tasks as they work since 8.8: candidate groups, a priority computed from the data, a
task listener that checks the decision before the task may complete, and a reminder that does
not take the task away from anyone.

![Loan application process](docs/loan-application.png)

## The process

1. **Score applicant.** The [LoanWorkers](src/main/java/dev/kanthak/examples/loan/LoanWorkers.java)
   stand in for a credit bureau: a loan up to one year of income scores 750, a larger one 620.
2. **Score high enough?** From 700 the loan goes straight to the offer.
3. **Review application.** Below 700 a Camunda user task is created for the candidate group
   `credit-officers`. Its priority is a FEEL expression: 80 for loans above 100 000, otherwise
   50, so that Tasklist sorts the large cases first. The officer completes the task with
   `approved` and, when rejecting, `rejectionReason`.
4. **The completing listener.** Before the engine completes the task, it creates a job for the
   task listener `check-review-decision`.
   [ReviewDecisionListener](src/main/java/dev/kanthak/examples/loan/ReviewDecisionListener.java)
   reads the variables sent with the completion and denies it when `approved` is missing or when
   a rejection has no reason. A denied completion leaves the task open, and the caller gets a
   `409 Conflict` with the listener's reason. The rule holds for every way of completing the
   task, whether through Tasklist, a custom portal or the API.
5. **1 day.** A non-interrupting timer on the task sends a reminder after one day and leaves the
   task where it is.
6. **Approved?** The decision leads to the offer or to the rejection letter.

## Tests

[LoanApplicationProcessTest](src/test/java/dev/kanthak/examples/loan/LoanApplicationProcessTest.java)
plays the credit officer through the Orchestration Cluster API:

| Test | What it checks |
| --- | --- |
| `approvesASmallLoanWithoutAPerson` | A high score skips the user task |
| `sendsALargeLoanToTheCreditOfficers` | The task has the candidate group `credit-officers` and priority 80; approving it leads to the offer |
| `deniesARejectionWithoutAReason` | The listener denies a rejection without a reason (409, task stays open); a second completion with a reason goes through |
| `remindsTheOfficersAfterADayWithoutClosingTheTask` | After the engine clock moves 25 hours forward, the reminder has been sent and the task is still open |

```shell
mvn verify
```

## Trying it with a local Camunda

Start c8run or the Docker Compose setup, run `mvn spring-boot:run`, and start an application
that needs a review:

```shell
curl -X POST http://localhost:8080/v2/process-instances \
  -H 'Content-Type: application/json' \
  -d '{"processDefinitionId": "loan-application",
       "variables": {"applicationId": "L-100", "amount": 150000, "monthlyIncome": 5000}}'
```

Open Tasklist, claim *Review application* and try to reject it without a reason: the listener
refuses the completion and the task stays open.
