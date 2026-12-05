package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Exact configurable per-resource rate table; no ProjectE or Minecraft dependency. */
public final class ResourceRateProvider implements ValuationProfiles.Factory<ResourceRateProvider.Debit> {
    public static final String ID = "tyr_economy:resource_rates";
    public record Debit(String resource, ValuationAmount quantity) {
        public Debit {
            ValuationProfiles.requireId(resource);
            Objects.requireNonNull(quantity);
        }
    }
    @Override public ValuationProfiles.Provider<Debit> bind(Map<String,String> settings) {
        var parsed = new HashMap<String,ValuationAmount>();
        settings.forEach((id, text) -> {
            ValuationProfiles.requireId(id);
            String[] parts = text.split("/", -1);
            if (parts.length > 2 || !parts[0].matches("[0-9]+")
                    || (parts.length == 2 && !parts[1].matches("[0-9]+")))
                throw new IllegalArgumentException("Invalid rational rate: " + id);
            parsed.put(id, new ValuationAmount(new BigInteger(parts[0]),
                parts.length == 2 ? new BigInteger(parts[1]) : BigInteger.ONE));
        });
        var table = Map.copyOf(parsed);
        return debit -> {
            var rate = table.get(debit.resource());
            return rate == null ? ValuationProfiles.Value.unavailable()
                : ValuationProfiles.Value.valued(rate.times(debit.quantity()));
        };
    }
}
