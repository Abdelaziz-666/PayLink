package com.paylink.payment.application.scheduler;

import com.paylink.payment.application.command.PaymentCommandExecutor;
import com.paylink.payment.application.command.RequeryUnknownPaymentCommand;
import com.paylink.payment.infrastructure.persistence.BillerInteractionJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.payment.infrastructure.persistence.PaymentPersistenceMapper;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryJpaRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.WalletOperationsPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class UnknownPaymentRequeryScheduler {

    private final PaymentJpaRepository paymentRepository;
    private final PaymentStateHistoryJpaRepository historyRepository;
    private final BillerInteractionJpaRepository interactionRepository;
    private final PaymentPersistenceMapper mapper;
    private final BillerGatewayPort billerGatewayPort;
    private final WalletOperationsPort walletOperationsPort;
    private final AuditLogPort auditLogPort;
    private final PaymentCommandExecutor commandExecutor;
    private ApplicationEventPublisher eventPublisher;

    public UnknownPaymentRequeryScheduler(
            PaymentJpaRepository paymentRepository,
            PaymentStateHistoryJpaRepository historyRepository,
            BillerInteractionJpaRepository interactionRepository,
            PaymentPersistenceMapper mapper,
            BillerGatewayPort billerGatewayPort,
            WalletOperationsPort walletOperationsPort,
            AuditLogPort auditLogPort,
            PaymentCommandExecutor commandExecutor
    ) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.interactionRepository = interactionRepository;
        this.mapper = mapper;
        this.billerGatewayPort = billerGatewayPort;
        this.walletOperationsPort = walletOperationsPort;
        this.auditLogPort = auditLogPort;
        this.commandExecutor = commandExecutor;
    }

    /** Optional: when no publisher is set (for example in unit tests) no events are published. */
    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(fixedDelayString = "${paylink.payment.requery-poll-ms:30000}")
    @Transactional
    public int processDueUnknownPayments() {
        List<PaymentEntity> duePayments = paymentRepository
                .findByStateAndNextRetryAtLessThanEqual(PaymentStatus.UNKNOWN, Instant.now());

        int count = 0;
        for (PaymentEntity entity : duePayments) {
            RequeryUnknownPaymentCommand command = new RequeryUnknownPaymentCommand(
                    entity.getPaymentId(),
                    paymentRepository,
                    historyRepository,
                    interactionRepository,
                    mapper,
                    billerGatewayPort,
                    walletOperationsPort,
                    auditLogPort
            ).withEventPublisher(eventPublisher);
            commandExecutor.execute(command);
            count++;
        }
        return count;
    }
}