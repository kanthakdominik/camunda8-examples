package dev.kanthak.examples.loan;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Runs the job workers of the loan application process and deploys the process on startup. */
@SpringBootApplication
@Deployment(resources = "classpath*:*.bpmn")
public class LoanApprovalApplication {

  public static void main(String[] args) {
    SpringApplication.run(LoanApprovalApplication.class, args);
  }
}
