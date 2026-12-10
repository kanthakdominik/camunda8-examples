package dev.kanthak.examples.refund;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Runs the refund agent and its tools, and deploys the process on startup. */
@SpringBootApplication
@Deployment(resources = "classpath*:*.bpmn")
public class RefundAgentApplication {

  public static void main(String[] args) {
    SpringApplication.run(RefundAgentApplication.class, args);
  }
}
