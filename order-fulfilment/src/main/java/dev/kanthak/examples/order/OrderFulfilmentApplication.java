package dev.kanthak.examples.order;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Runs the job workers of the order fulfilment process and deploys the process and the
 * shipping decision to the cluster on startup.
 */
@SpringBootApplication
@Deployment(resources = {"classpath*:*.bpmn", "classpath*:*.dmn"})
public class OrderFulfilmentApplication {

  public static void main(String[] args) {
    SpringApplication.run(OrderFulfilmentApplication.class, args);
  }
}
