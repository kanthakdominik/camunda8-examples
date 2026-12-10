package dev.kanthak.examples.refund;

import dev.kanthak.examples.refund.Planner.CallTool;
import dev.kanthak.examples.refund.Planner.Finish;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The agent loop, driven by the engine. Each job of type "refund-agent" is one turn: the agent
 * reads what is known so far, asks the planner for the next step, and completes the job with an
 * ad-hoc sub-process result. That result either activates one tool inside the sub-process or
 * fulfils the completion condition. When the tool completes, the engine creates the next job.
 *
 * <p>Every decision is appended to {@code agentLog} with its reason, so that Operate shows why
 * the agent did what it did. Camunda's AI Agent Sub-process template runs the same loop with a
 * language model in place of the planner.
 */
@Component
public class RefundAgent {

  private static final Logger log = LoggerFactory.getLogger(RefundAgent.class);

  private final Planner planner;

  public RefundAgent(Planner planner) {
    this.planner = planner;
  }

  @JobWorker(type = "refund-agent", autoComplete = false)
  public void turn(JobClient client, ActivatedJob job) {
    Map<String, Object> facts = job.getVariablesAsMap();
    List<Object> agentLog = new ArrayList<>();
    if (facts.get("agentLog") instanceof List<?> earlier) {
      agentLog.addAll(earlier);
    }

    var step = planner.next(facts);
    switch (step) {
      case CallTool call -> {
        log.info("Request {}: calling {} ({})", facts.get("requestId"), call.elementId(), call.reason());
        agentLog.add(Map.of("action", call.elementId(), "reason", call.reason()));
        client
            .newCompleteCommand(job)
            .variable("agentLog", agentLog)
            .withResult(r -> r.forAdHocSubProcess().activateElement(call.elementId()))
            .send()
            .join();
      }
      case Finish finish -> {
        log.info("Request {}: done, {} ({})", facts.get("requestId"), finish.outcome(), finish.reason());
        agentLog.add(Map.of("action", "finish", "reason", finish.reason()));
        client
            .newCompleteCommand(job)
            .variables(Map.of("agentLog", agentLog, "outcome", finish.outcome()))
            .withResult(r -> r.forAdHocSubProcess().completionConditionFulfilled(true))
            .send()
            .join();
      }
    }
  }
}
