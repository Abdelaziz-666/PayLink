package com.paylink.billerintegration.domain.adapter;

import com.paylink.billerintegration.domain.exception.BillerIntegrationException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class BillerAdapterFactory {

    private final Map<String, BillerAdapter> adaptersByCode;

    public BillerAdapterFactory(List<BillerAdapter> adapters) {
        this.adaptersByCode = adapters.stream()
                .collect(Collectors.toUnmodifiableMap(
                        a -> a.supportedBillerCode().trim().toUpperCase(),
                        Function.identity()
                ));
    }

    public BillerAdapter getAdapter(String billerCode) {
        if (billerCode == null || billerCode.isBlank()) {
            throw BillerIntegrationException.unsupportedBiller("NULL");
        }
        BillerAdapter adapter = adaptersByCode.get(billerCode.trim().toUpperCase());
        if (adapter == null) {
            throw BillerIntegrationException.unsupportedBiller(billerCode);
        }
        return adapter;
    }

    public boolean supports(String billerCode) {
        return billerCode != null && adaptersByCode.containsKey(billerCode.trim().toUpperCase());
    }
}