# Refund agent in an ad-hoc sub-process

An agentic process without a fixed path. The tools an agent may use (look up the order, check the
refund policy, ask a person, issue the refund) sit unconnected inside an ad-hoc sub-process. A job
worker plays the agent: on every turn it looks at what is known so far, picks the next tool or
decides it is done, and tells the engine through the job result. The engine runs the tool, and when
the tool finishes it asks the agent again.

![Refund request process](docs/refund-request.png)

## How the loop works

1. **The sub-process has a job type.** `handle-refund` is an ad-hoc sub-process with
   `zeebe:taskDefinition type="refund-agent"`. Instead of activating elements by an expression, the
   engine creates a job of that type when the sub-process starts and again after every inner
   element completes.
2. **The agent takes a turn.** [RefundAgent](src/main/java/dev/kanthak/examples/refund/RefundAgent.java)
   reads the variables, asks the [Planner](src/main/java/dev/kanthak/examples/refund/Planner.java)
   for the next step and appends the step with its reason to `agentLog`, so Operate shows why the
   agent did what it did.
3. **The result activates a tool.** The job is completed with
   `withResult(r -> r.forAdHocSubProcess().activateElement("get-order"))`. The tool is an ordinary
   BPMN element: a service task handled by
   [RefundTools](src/main/java/dev/kanthak/examples/refund/RefundTools.java), or the user task
   `approve-refund` for the group `refund-approvers`, which waits for a person like any other user
   task.
4. **The result ends the loop.** When the planner has an answer, the job is completed with
   `completionConditionFulfilled(true)` and the variable `outcome` (`refunded` or `rejected`), and
   the process leaves the sub-process.

## Where the language model would go

[RuleBasedPlanner](src/main/java/dev/kanthak/examples/refund/RuleBasedPlanner.java) is a
deterministic stand-in for a model, so that the example runs and is tested without a model
provider and an API key. It follows the rules a prompt would give a model: find the order, check
the policy, ask a person above 200, then refund or stop. Replacing it with a call to a model means
implementing one method, `Step next(Map<String, Object> facts)`.

The engine side does not change. Camunda's AI Agent connector, used as the job worker of an ad-hoc
sub-process (the AI Agent Sub-process element template), runs the same loop with a model and lets
you configure the provider, the system prompt and memory in the Modeler. This example shows what
happens underneath, and why the process stays in control: the agent can only choose among the
elements in the sub-process, a person approves large refunds, and every step is in the history.

## Tests

[RefundRequestProcessTest](src/test/java/dev/kanthak/examples/refund/RefundRequestProcessTest.java)
runs on Camunda Process Test with Testcontainers.

| Test | What it checks |
| --- | --- |
| `refundsASmallOrderWithoutAPerson` | Order O-1 (80, 10 days old): order, policy and refund, no user task, outcome `refunded` |
| `asksAPersonBeforeRefundingALargeOrder` | Order O-2 (900): the agent activates `approve-refund`, the test approves, then the refund is issued |
| `stopsWhenTheApproverDeclines` | Order O-2 again: the approver declines and the agent finishes with `rejected` without issuing a refund |
| `rejectsAnOrderOutsideTheRefundPeriod` | Order O-3 (60 days old): the policy check fails and the agent stops before asking anyone |

```shell
mvn verify
```
