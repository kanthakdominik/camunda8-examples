package dev.kanthak.examples.refund;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * A deterministic stand-in for a language model, so that the example runs and is tested without
 * a model provider and an API key. It follows the same rules a prompt would give a model: find the
 * order, check the policy, ask a person above 200, then refund or stop.
 */
@Component
public class RuleBasedPlanner implements Planner {

  static final BigDecimal APPROVAL_LIMIT = new BigDecimal("200");

  @Override
  public Step next(Map<String, Object> facts) {
    if (facts.get("refundId") != null) {
      return new Finish("refunded", "The refund was issued");
    }
    if (facts.get("order") == null) {
      return new CallTool("get-order", "I need the order before I can judge the request");
    }
    @SuppressWarnings("unchecked")
    Map<String, Object> policy = (Map<String, Object>) facts.get("policy");
    if (policy == null) {
      return new CallTool("check-refund-policy", "I need to know whether the order may be refunded");
    }
    if (!Boolean.TRUE.equals(policy.get("eligible"))) {
      return new Finish("rejected", "The refund policy does not allow it: " + policy.get("reason"));
    }
    @SuppressWarnings("unchecked")
    Map<String, Object> order = (Map<String, Object>) facts.get("order");
    BigDecimal amount = new BigDecimal(order.get("amount").toString());
    boolean needsApproval = amount.compareTo(APPROVAL_LIMIT) > 0;
    Object approved = facts.get("approved");
    if (needsApproval && approved == null) {
      return new CallTool("approve-refund", "Refunds above " + APPROVAL_LIMIT + " need a person's approval");
    }
    if (needsApproval && !Boolean.TRUE.equals(approved)) {
      return new Finish("rejected", "The approver declined the refund");
    }
    return new CallTool("issue-refund", "The order is eligible and approved where needed");
  }
}
