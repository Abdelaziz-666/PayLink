package com.paylink.billercatalog.infrastructure.persistence.mapper;

import com.paylink.billercatalog.domain.model.*;
import com.paylink.billercatalog.infrastructure.persistence.entity.*;
import com.paylink.shared.domain.vo.Money;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BillerCatalogMapper {

    public Biller toDomain(BillerEntity e) {
        return new Biller(
                e.getBillerId(), e.getBillerCode(), e.getName(), e.getCategory(),
                e.getProtocol(), e.getResponseMode(), e.isSupportsAsyncCallback(),
                e.getTimeoutSeconds(), e.getCallbackDeadlineMinutes(), e.isActive()
        );
    }

    public BillerEntity toEntity(Biller d) {
        return new BillerEntity(
                d.getBillerId(), d.getBillerCode(), d.getName(), d.getCategory(),
                d.getProtocol(), d.getResponseMode(), d.isSupportsAsyncCallback(),
                d.getTimeoutSeconds(), d.getCallbackDeadlineMinutes(), d.isActive()
        );
    }

    public BillerService toDomain(ServiceEntity e) {
        List<ServiceInputField> fields = e.getInputFields().stream()
                .map(f -> new ServiceInputField(
                        f.getFieldId(), e.getServiceId(), f.getFieldKey(),
                        f.getLabel(), f.getDataType(), f.getValidationRegex(), f.isRequired()))
                .toList();

        List<FeeTier> tiers = e.getFeeTiers().stream()
                .map(t -> new FeeTier(
                        t.getTierId(), e.getServiceId(),
                        Money.ofEgp(t.getUpToAmountEgp()), Money.ofEgp(t.getFeeAmountEgp())))
                .toList();

        return new BillerService(
                e.getServiceId(), e.getBillerId(), e.getServiceCode(), e.getName(),
                e.getFeeModelType(), e.isSupportsInquiry(),
                Money.ofEgp(e.getMinAmountEgp()), Money.ofEgp(e.getMaxAmountEgp()),
                e.getBaseFeeValue(), Money.ofEgp(e.getMinFeeEgp()), e.isActive(),
                fields, tiers
        );
    }

    public ServiceEntity toEntity(BillerService d) {
        ServiceEntity entity = new ServiceEntity(
                d.getServiceId(), d.getBillerId(), d.getServiceCode(), d.getName(),
                d.getFeeModelType(), d.isSupportsInquiry(),
                d.getMinAmount().amount(), d.getMaxAmount().amount(),
                d.getBaseFeeValue(), d.getMinFee().amount(), d.isActive()
        );
        d.getInputFields().forEach(f -> entity.getInputFields().add(
                new ServiceInputFieldEntity(f.fieldId(), entity, f.fieldKey(),
                        f.label(), f.dataType(), f.validationRegex(), f.required())
        ));
        d.getFeeTiers().forEach(t -> entity.getFeeTiers().add(
                new FeeTierEntity(t.tierId(), entity, t.upToAmount().amount(), t.feeAmount().amount())
        ));
        return entity;
    }

    public BillInquiry toDomain(BillInquiryEntity e) {
        return new BillInquiry(
                e.getInquiryId(), e.getServiceId(), e.getInitiatedByUserId(),
                e.getBillerAccountRef(), e.getInputPayload(), e.getBillerInquiryRef(),
                e.getDueAmountEgp() != null ? Money.ofEgp(e.getDueAmountEgp()) : null,
                e.getStatus(), e.getCreatedAt()
        );
    }

    public BillInquiryEntity toEntity(BillInquiry d) {
        return new BillInquiryEntity(
                d.inquiryId(), d.serviceId(), d.initiatedByUserId(),
                d.billerAccountRef(), d.inputPayload(), d.billerInquiryRef(),
                d.dueAmount() != null ? d.dueAmount().amount() : null,
                d.status(), d.createdAt()
        );
    }
}