package dev.kanthak.examples.loan;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.api.worker.JobClient;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The completing task listener of "Review application". The engine creates this job when someone
 * tries to complete the task and waits for it before it completes the task. The listener sees the
 * variables sent with the completion, so it can check the officer's decision.
 *
 * <p>A rejection without a reason is denied: the task stays open with the officer, and the
 * process does not move on. This rule lives in one place, next to the process, instead of in
 * every task application that could complete the task (Tasklist, a custom portal, the API).
 */
@Component
public class ReviewDecisionListener {

  private static final Logger log = LoggerFactory.getLogger(ReviewDecisionListener.class);

  @JobWorker(type = "check-review-decision", autoComplete = false)
  public void checkDecision(JobClient client, ActivatedJob job) {
    Map<String, Object> variables = job.getVariablesAsMap();
    Object approved = variables.get("approved");
    Object reason = variables.get("rejectionReason");

    String problem = null;
    if (!(approved instanceof Boolean)) {
      problem = "The decision 'approved' must be true or false";
    } else if (!(Boolean) approved && (reason == null || reason.toString().isBlank())) {
      problem = "A rejection needs a reason in 'rejectionReason'";
    }

    if (problem != null) {
      log.info("Completion of task {} denied: {}", job.getElementInstanceKey(), problem);
      final String deniedReason = problem;
      client.newCompleteCommand(job).withResult(r -> r.forUserTask().deny(true, deniedReason)).send().join();
    } else {
      client.newCompleteCommand(job).send().join();
    }
  }
}
