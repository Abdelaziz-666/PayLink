package com.paylink.billerintegration.domain.adapter;

import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchCommand;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerInquiryPort.BillerInquiryCommand;
import com.paylink.shared.ports.BillerInquiryPort.BillerInquiryResult;

public interface BillerAdapter {

    
    String supportedBillerCode();

    BillerInquiryResult inquire(BillerInquiryCommand command, int timeoutSeconds);

    BillerDispatchResult dispatch(BillerDispatchCommand command, int timeoutSeconds);

    BillerDispatchResult requery(String paymentReference, String billerTxRef, int timeoutSeconds);
}