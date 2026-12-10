package dev.kanthak.examples.invoice;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Runs the job workers of the invoice batch process and deploys the process on startup. */
@SpringBootApplication
@Deployment(resources = "classpath*:*.bpmn")
public class InvoiceBatchApplication {

  public static void main(String[] args) {
    SpringApplication.run(InvoiceBatchApplication.class, args);
  }
}
