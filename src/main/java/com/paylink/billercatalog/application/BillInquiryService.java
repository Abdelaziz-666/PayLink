package com.paylink.billercatalog.application;

import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.billercatalog.domain.model.BillInquiry;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.repository.BillInquiryRepository;
import com.paylink.billercatalog.domain.repository.BillerRepository;
import com.paylink.billercatalog.domain.repository.BillerServiceRepository;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerInquiryPort;
import com.paylink.shared.ports.FeeCalculatorPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class BillInquiryService {

    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final BillInquiryRepository inquiryRepository;
    private final BillerInquiryPort billerInquiryPort;
    private final FeeCalculatorPort feeCalculatorPort;

    public BillInquiryService(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            BillInquiryRepository inquiryRepository,
            BillerInquiryPort billerInquiryPort,
            FeeCalculatorPort feeCalculatorPort
    ) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
        this.inquiryRepository = inquiryRepository;
        this.billerInquiryPort = billerInquiryPort;
        this.feeCalculatorPort = feeCalculatorPort;
    }

    @Transactional
    public InquiryQuote executeInquiry(UUID userId, UUID serviceId, String billerAccountRef,
                                       Map<String, String> inputPayload, boolean isAgentAssisted) {
        BillerService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> BillerCatalogException.notFound("Service", serviceId));
        Biller biller = billerRepository.findById(service.getBillerId())
                .orElseThrow(() -> BillerCatalogException.notFound("Biller", service.getBillerId()));

        biller.assertActive();
        service.assertActive();
        service.assertSupportsInquiry();
        service.validateInputPayload(inputPayload);

        var result = billerInquiryPort.inquireBill(new BillerInquiryPort.BillerInquiryCommand(
                biller.getBillerId(), biller.getBillerCode(), service.getServiceCode(),
                billerAccountRef, inputPayload
        ));

        if (!result.success() || result.dueAmount() == null) {
            inquiryRepository.save(BillInquiry.failed(serviceId, userId, billerAccountRef, inputPayload));
            throw new BillerCatalogException(
                    result.errorCode() != null ? result.errorCode() : "INQUIRY_FAILED",
                    result.errorMessage() != null ? result.errorMessage() : "Biller inquiry failed"
            );
        }

        BillInquiry saved = inquiryRepository.save(BillInquiry.success(
                serviceId, userId, billerAccountRef, inputPayload,
                result.billerInquiryRef(), result.dueAmount()
        ));

        var feeResult = feeCalculatorPort.calculate(
                biller.getBillerId(), service.getServiceId(), result.dueAmount(),
                isAgentAssisted, Instant.now()
        );
        Money totalAmount = result.dueAmount().add(feeResult.feeAmount());

        return new InquiryQuote(
                saved.inquiryId(), biller.getBillerCode(), service.getServiceCode(),
                billerAccountRef, saved.billerInquiryRef(),
                result.dueAmount(), feeResult.feeAmount(), totalAmount,
                feeResult.appliedPromotionId()
        );
    }

    public record InquiryQuote(
            UUID inquiryId,
            String billerCode,
            String serviceCode,
            String billerAccountRef,
            String billerInquiryRef,
            Money dueAmount,
            Money serviceFee,
            Money totalAmount,
            UUID appliedPromotionId
    ) {}
}