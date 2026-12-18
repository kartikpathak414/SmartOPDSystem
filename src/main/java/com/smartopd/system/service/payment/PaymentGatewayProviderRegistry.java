
package com.smartopd.system.service.payment;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PaymentGatewayProviderRegistry {

    private final Map<String, PaymentGatewayProvider> providers;

    public PaymentGatewayProviderRegistry(
            List<PaymentGatewayProvider> providers) {

        this.providers = providers.stream()
                .collect(Collectors.toUnmodifiableMap(
                        provider -> normalize(provider.getProviderName()),
                        Function.identity(),
                        (first, duplicate) -> {
                            throw new IllegalStateException(
                                    "Duplicate payment gateway provider: "
                                            + first.getProviderName()
                            );
                        }
                ));
    }

    public PaymentGatewayProvider getProvider(String providerName) {

        PaymentGatewayProvider provider =
                providers.get(normalize(providerName));

        if (provider == null) {
            throw new IllegalArgumentException(
                    "Unsupported payment gateway: " + providerName
            );
        }

        return provider;
    }

    public boolean supports(String providerName) {
        return providers.containsKey(normalize(providerName));
    }

    private String normalize(String providerName) {

        if (providerName == null || providerName.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment gateway provider name is required."
            );
        }

        return providerName.trim().toUpperCase(Locale.ROOT);
    }
}
