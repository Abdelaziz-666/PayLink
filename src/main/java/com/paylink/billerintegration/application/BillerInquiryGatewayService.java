package com.paylink.billerintegration.application;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.domain.adapter.BillerAdapterFactory;
import com.paylink.billerintegration.domain.exception.BillerIntegrationException;
import com.paylink.shared.ports.BillerInquiryPort;
import com.paylink.shared.ports.BillerMetadataPort;
import org.springframework.stereotype.Service;

@Service
public class BillerInquiryGatewayService implements BillerInquiryPort {

    private final BillerAdapterFactory adapterFactory;
    private final BillerMetadataPort billerMetadataPort;

    public BillerInquiryGatewayService(BillerAdapterFactory adapterFactory, BillerMetadataPort billerMetadataPort) {
        this.adapterFactory = adapterFactory;
        this.billerMetadataPort = billerMetadataPort;
    }

    @Override
    public BillerInquiryResult inquireBill(BillerInquiryCommand command) {
        var meta = billerMetadataPort.findById(command.billerId())
                .orElseThrow(() -> BillerIntegrationException.unsupportedBiller(String.valueOf(command.billerId())));
        if (!meta.active()) {
            throw BillerIntegrationException.billerInactive(meta.billerCode());
        }
        BillerAdapter adapter = adapterFactory.getAdapter(meta.billerCode());
        return adapter.inquire(command, meta.timeoutSeconds());
    }
}