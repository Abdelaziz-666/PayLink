package com.paylink.unit.fraud;

import com.paylink.fraud.application.FraudEvaluationService;
import com.paylink.fraud.domain.chain.AccountBlockedCheck;
import com.paylink.fraud.domain.chain.DailyLimitCheck;
import com.paylink.fraud.domain.chain.FraudCheckContext;
import com.paylink.fraud.domain.chain.FraudCheckHandler;
import com.paylink.fraud.domain.chain.SingleLimitCheck;
import com.paylink.fraud.domain.chain.VelocityRuleCheck;
import com.paylink.fraud.domain.port.FraudCheckDataSource;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AccountCompliancePort.CustomerTierSnapshot;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckCommand;
import com.paylink.shared.ports.FraudCheckPort.FraudCheckResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FraudChainDomainTest {

    private FraudCheckDataSource dataSource;
    private FraudCheckHandler chain;
    private UUID customerId;
    private Instant now;
    private CustomerTierSnapshot basicTier;

    @BeforeEach
    void setUp() {
        dataSource = mock(FraudCheckDataSource.class);
        chain = new AccountBlockedCheck();
        chain.linkWith(new SingleLimitCheck())
                .linkWith(new DailyLimitCheck())
                .linkWith(new VelocityRuleCheck());

        customerId = UUID.randomUUID();
        now = Instant.parse("2026-12-16T14:00:00Z");
        basicTier = new CustomerTierSnapshot(
                customerId,
                VerificationLevel.BASIC,
                Money.ofEgp("5.00"),
                Money.ofEgp("10000.00"),
                Money.ofEgp("5000.00"),
                5,
                60,
                10,
                "Africa/Cairo"
        );
    }

    @Test
    void passesWhenAllChecksSucceedAndCachesTierLookup() {
        when(dataSource.isUserBlocked(customerId)).thenReturn(false);
        when(dataSource.loadTier(customerId)).thenReturn(basicTier);
        when(dataSource.totalSpentSince(eq(customerId), any())).thenReturn(Money.ofEgp("1000.00"));
        when(dataSource.countPaymentsSince(eq(customerId), any())).thenReturn(4L);

        FraudCheckContext ctx = new FraudCheckContext(customerId, customerId, Money.ofEgp("500.00"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isTrue();
        verify(dataSource, times(1)).loadTier(customerId);
        verify(dataSource, never()).recordDailyLimitBreach(any());
        verify(dataSource, never()).blockForVelocity(any(), any());
    }

    @Test
    void rejectsImmediatelyWhenInitiatingActorIsBlocked() {
        UUID agentUserId = UUID.randomUUID();
        when(dataSource.isUserBlocked(agentUserId)).thenReturn(true);

        FraudCheckContext ctx = new FraudCheckContext(agentUserId, customerId, Money.ofEgp("100.00"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isFalse();
        assertThat(result.rejectionReason()).containsIgnoringCase("blocked");
        verify(dataSource, never()).loadTier(any());
    }

    @Test
    void rejectsWhenCustomerIsBlockedInAgentAssistedPayment() {
        UUID agentUserId = UUID.randomUUID();
        when(dataSource.isUserBlocked(agentUserId)).thenReturn(false);
        when(dataSource.isUserBlocked(customerId)).thenReturn(true);

        FraudCheckContext ctx = new FraudCheckContext(agentUserId, customerId, Money.ofEgp("100.00"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isFalse();
        assertThat(result.rejectionReason()).containsIgnoringCase("customer account is blocked");
        verify(dataSource, never()).loadTier(any());
    }

    @Test
    void rejectsWhenTotalExceedsSingleTransactionLimit() {
        when(dataSource.isUserBlocked(customerId)).thenReturn(false);
        when(dataSource.loadTier(customerId)).thenReturn(basicTier);

        FraudCheckContext ctx = new FraudCheckContext(customerId, customerId, Money.ofEgp("10002.50"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isFalse();
        assertThat(result.rejectionReason()).contains("10000.00");
        verify(dataSource, never()).totalSpentSince(any(), any());
    }

    @Test
    void rejectsAndRecordsBreachWhenDailyLimitExceeded() {
        when(dataSource.isUserBlocked(customerId)).thenReturn(false);
        when(dataSource.loadTier(customerId)).thenReturn(basicTier);
        when(dataSource.totalSpentSince(eq(customerId), any())).thenReturn(Money.ofEgp("4800.00"));

        FraudCheckContext ctx = new FraudCheckContext(customerId, customerId, Money.ofEgp("250.00"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isFalse();
        assertThat(result.rejectionReason()).contains("5000.00");
        verify(dataSource).recordDailyLimitBreach(customerId);
        verify(dataSource, never()).countPaymentsSince(any(), any());
    }

    @Test
    void allowsFifthPaymentWithinWindowAndBlocksOnSixth() {
        when(dataSource.isUserBlocked(customerId)).thenReturn(false);
        when(dataSource.loadTier(customerId)).thenReturn(basicTier);
        when(dataSource.totalSpentSince(eq(customerId), any())).thenReturn(Money.zero());

        // 5th payment (4 prior payments in 60s) -> allowed
        when(dataSource.countPaymentsSince(customerId, now.minusSeconds(60))).thenReturn(4L);
        FraudCheckResult fifth = chain.handle(
                new FraudCheckContext(customerId, customerId, Money.ofEgp("100.00"), now, dataSource));
        assertThat(fifth.allowed()).isTrue();
        verify(dataSource, never()).blockForVelocity(any(), any());

        // 6th payment (5 prior payments in 60s) -> rejected and temporarily blocked for 10 min
        when(dataSource.countPaymentsSince(customerId, now.minusSeconds(60))).thenReturn(5L);
        FraudCheckResult sixth = chain.handle(
                new FraudCheckContext(customerId, customerId, Money.ofEgp("100.00"), now, dataSource));
        assertThat(sixth.allowed()).isFalse();
        assertThat(sixth.rejectionReason()).contains("10 minutes");
        verify(dataSource).blockForVelocity(eq(customerId), any());
    }

    @Test
    void skipsCustomerLimitChecksForUnregisteredWalkInCustomer() {
        UUID agentUserId = UUID.randomUUID();
        when(dataSource.isUserBlocked(agentUserId)).thenReturn(false);

        FraudCheckContext ctx = new FraudCheckContext(agentUserId, null, Money.ofEgp("200.00"), now, dataSource);
        FraudCheckResult result = chain.handle(ctx);

        assertThat(result.allowed()).isTrue();
        verify(dataSource, never()).loadTier(any());
    }

    @Test
    void fraudEvaluationServiceLocksCustomerBeforeEvaluatingChain() {
        when(dataSource.isUserBlocked(customerId)).thenReturn(false);
        when(dataSource.loadTier(customerId)).thenReturn(basicTier);
        when(dataSource.totalSpentSince(eq(customerId), any())).thenReturn(Money.zero());
        when(dataSource.countPaymentsSince(eq(customerId), any())).thenReturn(0L);

        FraudEvaluationService service = new FraudEvaluationService(dataSource);
        FraudCheckResult result = service.evaluate(
                new FraudCheckCommand(customerId, customerId, Money.ofEgp("100.00"))
        );

        assertThat(result.allowed()).isTrue();
        verify(dataSource).lockCustomer(customerId);
    }
}