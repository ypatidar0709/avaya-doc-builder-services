package com.avaya.eproject.iso.sow.ipt.handler;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Porting of the legacy {@code scHandlers} map + {@code registerHandler} + {@code fuzzyMatch}.
 *
 * <p>Spring injects every {@link SubCategoryHandler} bean; they are indexed by {@link
 * SubCategoryHandler#iptName()}. Lookup is exact first, then a {@code fuzzyMatch} fallback
 * (case-insensitive, ignoring surrounding whitespace) mirroring the legacy behaviour. A missing
 * handler is a hard validation error ("No handler defined for X") — see {@code IptImportService}.
 *
 * <p>The {@code genBasicHandler}/{@code addPricingToolHandler} factories that the legacy used to
 * synthesise per-offer handlers map onto registering additional {@link SubCategoryHandler} beans
 * (or a future {@code HandlerFactory}); the registry contract is unchanged.
 */
@Component
public class SubCategoryHandlerRegistry {

    private final Map<String, SubCategoryHandler> handlers;
    private final GenericOfferHandler fallback;

    public SubCategoryHandlerRegistry(List<SubCategoryHandler> beans, GenericOfferHandler fallback) {
        this.fallback = fallback;
        // Index every offer-specific handler by name; the generic fallback is not name-indexed.
        this.handlers = beans.stream()
                .filter(h -> h != fallback)
                .collect(Collectors.toMap(h -> normalize(h.iptName()), Function.identity(), (a, b) -> a));
    }

    /**
     * Exact (then normalised) resolution, falling back to the {@link GenericOfferHandler} when no
     * offer-specific handler is registered — mirroring the legacy {@code genBasicHandler} synthesis
     * (and {@code processOffer}'s silent skip rather than a hard failure).
     */
    public Optional<SubCategoryHandler> resolve(String iptName) {
        if (iptName == null) {
            return Optional.of(fallback);
        }
        return Optional.of(handlers.getOrDefault(normalize(iptName), fallback));
    }

    /** True when an offer-specific (non-fallback) handler exists for the name. */
    public boolean hasHandler(String iptName) {
        return iptName != null && handlers.containsKey(normalize(iptName));
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase();
    }
}
