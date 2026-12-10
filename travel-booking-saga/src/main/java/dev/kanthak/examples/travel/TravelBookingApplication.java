package dev.kanthak.examples.travel;

import io.camunda.client.annotation.Deployment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Runs the job workers of the travel booking saga and deploys the process on startup. */
@SpringBootApplication
@Deployment(resources = "classpath*:*.bpmn")
public class TravelBookingApplication {

  public static void main(String[] args) {
    SpringApplication.run(TravelBookingApplication.class, args);
  }
}
