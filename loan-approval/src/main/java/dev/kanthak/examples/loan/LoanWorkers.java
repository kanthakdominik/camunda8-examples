package dev.kanthak.examples.loan;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import java.math.BigDecimal;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** The automated steps of the loan application: scoring, the reminder and the two letters. */
@Component
public class LoanWorkers {

  private static final Logger log = LoggerFactory.getLogger(LoanWorkers.class);

  /**
   * A deliberately simple stand-in for a credit bureau: a loan up to one year of income scores
   * 750 and is approved automatically, anything larger scores 620 and goes to a credit officer.
   */
  @JobWorker(type = "score-applicant")
  public Map<String, Object> scoreApplicant(@Variable BigDecimal amount, @Variable BigDecimal monthlyIncome) {
    BigDecimal yearlyIncome = monthlyIncome.multiply(BigDecimal.valueOf(12));
    int score = amount.compareTo(yearlyIncome) <= 0 ? 750 : 620;
    return Map.of("creditScore", score);
  }

  @JobWorker(type = "remind-officers")
  public void remindOfficers(@Variable String applicationId) {
    log.info("Application {} has been waiting for a credit officer for a day", applicationId);
  }

  @JobWorker(type = "send-offer")
  public void sendOffer(@Variable String applicationId) {
    log.info("Loan offer sent for application {}", applicationId);
  }

  @JobWorker(type = "send-rejection")
  public void sendRejection(@Variable String applicationId, @Variable String rejectionReason) {
    log.info("Application {} rejected: {}", applicationId, rejectionReason);
  }
}
