package com.paylink.billerintegration.application;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.domain.adapter.BillerAdapterFactory;
import com.paylink.billerintegration.domain.exception.BillerIntegrationException;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerMetadataPort;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class BillerGatewayService implements BillerGatewayPort {

    private final BillerAdapterFactory adapterFactory;
    private final BillerMetadataPort billerMetadataPort;

    public BillerGatewayService(BillerAdapterFactory adapterFactory, BillerMetadataPort billerMetadataPort) {
        this.adapterFactory = adapterFactory;
        this.billerMetadataPort = billerMetadataPort;
    }

    @Override
    public BillerDispatchResult dispatchPayment(BillerDispatchCommand command) {
        var meta = resolveActiveBiller(command.billerId());
        BillerAdapter adapter = adapterFactory.getAdapter(meta.billerCode());
        return adapter.dispatch(command, meta.timeoutSeconds());
    }

    @Override
    public BillerDispatchResult requeryPayment(UUID billerId, String paymentReference, String billerTxRef) {
        var meta = resolveActiveBiller(billerId);
        BillerAdapter adapter = adapterFactory.getAdapter(meta.billerCode());
        return adapter.requery(paymentReference, billerTxRef, meta.timeoutSeconds());
    }

    private BillerMetadataPort.BillerMetadata resolveActiveBiller(UUID billerId) {
        var meta = billerMetadataPort.findById(billerId)
                .orElseThrow(() -> BillerIntegrationException.unsupportedBiller(String.valueOf(billerId)));
        if (!meta.active()) {
            throw BillerIntegrationException.billerInactive(meta.billerCode());
        }
        return meta;
    }
}