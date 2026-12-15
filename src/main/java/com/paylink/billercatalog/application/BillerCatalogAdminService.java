package com.paylink.billercatalog.application;

import com.paylink.billercatalog.domain.enums.CatalogEnums.*;
import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.billercatalog.domain.model.*;
import com.paylink.billercatalog.domain.repository.BillerRepository;
import com.paylink.billercatalog.domain.repository.BillerServiceRepository;
import com.paylink.shared.domain.enums.SharedEnums.BillerCategory;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BillerCatalogAdminService {

    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;

    public BillerCatalogAdminService(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            ObjectProvider<AuditLogPort> auditLogPortProvider
    ) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public Biller createBiller(UUID adminUserId, String billerCode, String name, BillerCategory category,
                               BillerProtocol protocol, ResponseMode responseMode,
                               boolean supportsAsyncCallback, int timeoutSeconds,
                               int callbackDeadlineMinutes, String reason) {
        if (billerRepository.existsByCode(billerCode)) {
            throw BillerCatalogException.duplicateCode("Biller", billerCode);
        }
        Biller biller = new Biller(
                null, billerCode, name, category, protocol, responseMode,
                supportsAsyncCallback, timeoutSeconds, callbackDeadlineMinutes, true
        );
        Biller saved = billerRepository.save(biller);

        recordAudit(adminUserId, "BILLER_CREATED", "BILLER", saved.getBillerId(),
                null, Map.of("billerCode", saved.getBillerCode(), "name", saved.getName(), "active", true), reason);
        return saved;
    }

    @Transactional
    public Biller updateBiller(UUID adminUserId, UUID billerId, String name, BillerCategory category,
                               BillerProtocol protocol, ResponseMode responseMode,
                               boolean supportsAsyncCallback, int timeoutSeconds,
                               int callbackDeadlineMinutes, String reason) {
        Biller biller = billerRepository.findById(billerId)
                .orElseThrow(() -> BillerCatalogException.notFound("Biller", billerId));

        Map<String, Object> oldSnapshot = Map.of(
                "name", biller.getName(), "protocol", biller.getProtocol().name(),
                "timeoutSeconds", biller.getTimeoutSeconds()
        );

        biller.updateDetails(name, category, protocol, responseMode,
                supportsAsyncCallback, timeoutSeconds, callbackDeadlineMinutes);
        Biller saved = billerRepository.save(biller);

        Map<String, Object> newSnapshot = Map.of(
                "name", saved.getName(), "protocol", saved.getProtocol().name(),
                "timeoutSeconds", saved.getTimeoutSeconds()
        );
        recordAudit(adminUserId, "BILLER_UPDATED", "BILLER", saved.getBillerId(), oldSnapshot, newSnapshot, reason);
        return saved;
    }

    @Transactional
    public Biller setBillerStatus(UUID adminUserId, UUID billerId, boolean active, String reason) {
        Biller biller = billerRepository.findById(billerId)
                .orElseThrow(() -> BillerCatalogException.notFound("Biller", billerId));

        boolean oldStatus = biller.isActive();
        if (active) biller.activate(); else biller.disable();
        Biller saved = billerRepository.save(biller);

        recordAudit(adminUserId, active ? "BILLER_ENABLED" : "BILLER_DISABLED", "BILLER",
                saved.getBillerId(), Map.of("active", oldStatus), Map.of("active", saved.isActive()), reason);
        return saved;
    }

    @Transactional
    public BillerService createService(UUID adminUserId, UUID billerId, String serviceCode, String name,
                                       FeeModelType feeModelType, boolean supportsInquiry,
                                       Money minAmount, Money maxAmount, BigDecimal baseFeeValue,
                                       Money minFee, List<ServiceInputField> inputFields,
                                       List<FeeTier> feeTiers, String reason) {
        billerRepository.findById(billerId)
                .orElseThrow(() -> BillerCatalogException.notFound("Biller", billerId));
        if (serviceRepository.existsByCode(serviceCode)) {
            throw BillerCatalogException.duplicateCode("Service", serviceCode);
        }

        UUID serviceId = UUID.randomUUID();
        List<ServiceInputField> boundFields = inputFields.stream()
                .map(f -> new ServiceInputField(null, serviceId, f.fieldKey(), f.label(),
                        f.dataType(), f.validationRegex(), f.required()))
                .toList();
        List<FeeTier> boundTiers = feeTiers.stream()
                .map(t -> new FeeTier(null, serviceId, t.upToAmount(), t.feeAmount()))
                .toList();

        BillerService service = new BillerService(
                serviceId, billerId, serviceCode, name, feeModelType, supportsInquiry,
                minAmount, maxAmount, baseFeeValue, minFee, true, boundFields, boundTiers
        );
        BillerService saved = serviceRepository.save(service);

        recordAudit(adminUserId, "SERVICE_CREATED", "SERVICE", saved.getServiceId(),
                null, Map.of("serviceCode", saved.getServiceCode(), "billerId", billerId.toString()), reason);
        return saved;
    }

    @Transactional
    public BillerService setServiceStatus(UUID adminUserId, UUID serviceId, boolean active, String reason) {
        BillerService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> BillerCatalogException.notFound("Service", serviceId));

        boolean oldStatus = service.isActive();
        if (active) service.activate(); else service.disable();
        BillerService saved = serviceRepository.save(service);

        recordAudit(adminUserId, active ? "SERVICE_ENABLED" : "SERVICE_DISABLED", "SERVICE",
                saved.getServiceId(), Map.of("active", oldStatus), Map.of("active", saved.isActive()), reason);
        return saved;
    }

    private void recordAudit(UUID actorUserId, String actionType, String entityType, UUID entityId,
                             Map<String, Object> oldValue, Map<String, Object> newValue, String reason) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditLogPort.AuditCommand(
                    actorUserId, null, "USER", actionType, entityType, entityId,
                    null, oldValue, newValue,
                    (reason != null && !reason.isBlank()) ? reason : actionType
            ));
        }
    }
}