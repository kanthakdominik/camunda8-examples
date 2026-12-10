package dev.kanthak.examples.invoice;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Stand-in for an external supplier registry that returns the VAT rate of a supplier. An outage
 * can be switched on per supplier, which lets the tests show what a technical failure does to one
 * instance of a multi-instance activity while the others carry on.
 */
@Component
public class SupplierRegistry {

  private static final Map<String, String> VAT_RATES = Map.of("S-1", "0.23", "S-2", "0.08", "S-3", "0.23");

  private final Set<String> outages = ConcurrentHashMap.newKeySet();

  public String vatRate(String supplierId) {
    if (outages.contains(supplierId)) {
      throw new RegistryUnavailableException("Supplier registry does not answer for " + supplierId);
    }
    String rate = VAT_RATES.get(supplierId);
    if (rate == null) {
      throw new IllegalArgumentException("Unknown supplier " + supplierId);
    }
    return rate;
  }

  public void startOutage(String supplierId) {
    outages.add(supplierId);
  }

  public void endOutage(String supplierId) {
    outages.remove(supplierId);
  }

  public static class RegistryUnavailableException extends RuntimeException {
    public RegistryUnavailableException(String message) {
      super(message);
    }
  }
}
