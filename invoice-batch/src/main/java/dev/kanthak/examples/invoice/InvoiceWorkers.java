package dev.kanthak.examples.invoice;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.CamundaError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Workers of the invoice batch: one job per invoice, then one job for the whole batch. */
@Component
public class InvoiceWorkers {

  private static final Logger log = LoggerFactory.getLogger(InvoiceWorkers.class);

  private final SupplierRegistry registry;

  public InvoiceWorkers(SupplierRegistry registry) {
    this.registry = registry;
  }

  /**
   * Runs once per invoice. The variable {@code invoice} is the local input element of the
   * multi-instance activity, so each job sees only its own invoice.
   *
   * <p>When the registry does not answer, the job fails with one retry less and a growing
   * backoff (1, 2, 4 seconds). After the last retry the engine raises an incident on this one
   * instance; the other invoices are not affected and the batch waits until an operator has
   * resolved the incident.
   */
  @JobWorker(type = "check-invoice")
  public Map<String, Object> checkInvoice(ActivatedJob job, @Variable Map<String, Object> invoice) {
    String supplierId = (String) invoice.get("supplierId");
    BigDecimal net = new BigDecimal(invoice.get("netAmount").toString());
    try {
      BigDecimal rate = new BigDecimal(registry.vatRate(supplierId));
      BigDecimal vat = net.multiply(rate).setScale(2, RoundingMode.HALF_UP);
      return Map.of(
          "checkedInvoice",
          Map.of("number", invoice.get("number"), "netAmount", net, "vatAmount", vat, "grossAmount", net.add(vat)));
    } catch (SupplierRegistry.RegistryUnavailableException e) {
      int retriesLeft = job.getRetries() - 1;
      int attempt = 3 - retriesLeft; // the model gives the task 3 retries
      Duration backoff = Duration.ofSeconds(1L << (attempt - 1));
      log.warn("Invoice {}: {} ({} retries left)", invoice.get("number"), e.getMessage(), retriesLeft);
      throw CamundaError.jobError(e.getMessage(), null, retriesLeft, backoff, e);
    }
  }

  /** Runs once, after every invoice has been checked, with the collected results. */
  @JobWorker(type = "book-batch")
  public Map<String, Object> bookBatch(@Variable String batchId, @Variable List<Map<String, Object>> checkedInvoices) {
    BigDecimal total =
        checkedInvoices.stream()
            .map(i -> new BigDecimal(i.get("grossAmount").toString()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    log.info("Batch {} booked: {} invoices, {} in total", batchId, checkedInvoices.size(), total);
    return Map.of("batchTotal", total);
  }
}
