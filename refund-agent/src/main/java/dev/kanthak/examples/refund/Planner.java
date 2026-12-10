package dev.kanthak.examples.refund;

import java.util.Map;

/**
 * Decides the agent's next step from what is known so far. This is the place where a language
 * model would sit: it would receive the goal, the descriptions of the tools and the results so
 * far, and answer with the next tool to call. The interface keeps the orchestration independent of
 * how the decision is made.
 */
public interface Planner {

  /** The next step: either a tool to activate, or the end of the work with an outcome. */
  sealed interface Step permits CallTool, Finish {}

  record CallTool(String elementId, String reason) implements Step {}

  record Finish(String outcome, String reason) implements Step {}

  Step next(Map<String, Object> knownFacts);
}
