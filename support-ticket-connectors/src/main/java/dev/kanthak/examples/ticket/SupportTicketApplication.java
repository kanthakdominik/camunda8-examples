package dev.kanthak.examples.ticket;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Deploys the support ticket process. There are no job workers here: every task of the process
 * is a connector, executed by the connector runtime next to the cluster.
 */
@SpringBootApplication
@Deployment(resources = "classpath*:*.bpmn")
public class SupportTicketApplication {

  public static void main(String[] args) {
    SpringApplication.run(SupportTicketApplication.class, args);
  }
}
