package io.github.heatwaveqc.tmm.economy.valuation;

import io.github.heatwaveqc.tyr.library.config.ConfigurationPublication;
import io.github.heatwaveqc.tyr.library.registry.RegistrationCatalog;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Named independent valuation profiles. Library owns registration and atomic
 * publication; Economy owns quotes, units, provider configuration and binding.
 * The host serializes reloads. Providers must bind immutable configuration
 * and respect the host's subject/thread lifecycle. This is not settlement.
 */
public final class ValuationProfiles<S> {
    public enum Status { VALUED, UNAVAILABLE, HELD }
    public record Value(Status status, ValuationAmount amount) {
        public Value {
            Objects.requireNonNull(status);
            if ((status == Status.VALUED) != (amount != null))
                throw new IllegalArgumentException("Only valued quotes carry amounts");
        }
        public static Value valued(ValuationAmount amount) { return new Value(Status.VALUED, amount); }
        public static Value unavailable() { return new Value(Status.UNAVAILABLE, null); }
        public static Value held() { return new Value(Status.HELD, null); }
    }
    public record Definition(String provider, String unit, Map<String,String> settings) {
        public Definition {
            requireId(provider);
            requireId(unit);
            settings = Map.copyOf(settings);
        }
    }
    /** Revision is scoped to this instance; it is not a payment authorization. */
    public record Quote(String profile, String provider, String unit, long revision, Value value) {}
    @FunctionalInterface public interface Provider<S> { Value quote(S subject); }
    @FunctionalInterface public interface Factory<S> { Provider<S> bind(Map<String,String> settings); }
    private record Bound<S>(String provider, String unit, Provider<S> implementation) {}
    private record Snapshot<S>(long revision, Map<String,Bound<S>> profiles) {
        private Snapshot { profiles = Map.copyOf(profiles); }
    }
    private final RegistrationCatalog<String,Factory<S>> factories = new RegistrationCatalog<>();
    private final ConfigurationPublication<Snapshot<S>> active =
        new ConfigurationPublication<>(new Snapshot<>(0, Map.of()));

    public void register(String id, Factory<S> factory) {
        factories.register(requireId(id), factory);
    }

    /** Validate/bind all definitions, then publish one complete immutable generation. */
    public long reload(Map<String,Definition> definitions) {
        var captured = factories.snapshot();
        var requested = Map.copyOf(definitions);
        return active.replace(() -> {
            var next = new HashMap<String,Bound<S>>();
            requested.forEach((id, definition) -> {
                requireId(id);
                var factory = captured.get(definition.provider());
                if (factory == null) throw new IllegalArgumentException("Unknown valuation provider: " + definition.provider());
                var provider = Objects.requireNonNull(factory.bind(definition.settings()), "bound provider");
                next.put(id, new Bound<>(definition.provider(), definition.unit(), provider));
            });
            return new Snapshot<>(Math.addExact(active.current().revision(), 1), next);
        }).revision();
    }

    public long revision() { return active.current().revision(); }

    /** No implicit fallback, unit conversion, global price or settlement. */
    public Quote quote(String profile, S subject) {
        Objects.requireNonNull(subject);
        var snapshot = active.current();
        var bound = snapshot.profiles().get(requireId(profile));
        if (bound == null) throw new IllegalArgumentException("Unknown valuation profile: " + profile);
        var value = Objects.requireNonNull(bound.implementation().quote(subject), "provider quote");
        return new Quote(profile, bound.provider(), bound.unit(), snapshot.revision(), value);
    }

    static String requireId(String id) {
        if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Expected namespaced valuation ID: " + id);
        return id;
    }
}
