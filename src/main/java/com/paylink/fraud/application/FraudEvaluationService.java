package com.paylink.fraud.application;

import com.paylink.fraud.domain.chain.AccountBlockedCheck;
import com.paylink.fraud.domain.chain.DailyLimitCheck;
import com.paylink.fraud.domain.chain.FraudCheckContext;
import com.paylink.fraud.domain.chain.FraudCheckHandler;
import com.paylink.fraud.domain.chain.SingleLimitCheck;
import com.paylink.fraud.domain.chain.VelocityRuleCheck;
import com.paylink.fraud.domain.port.FraudCheckDataSource;
import com.paylink.shared.ports.FraudCheckPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;

/**
 * The fraud module's entry point for the rest of the system.
 * Implementing FraudCheckPort makes this bean replace the "always pass" fallback in MissingPortsFallbackConfig.
 */
@Service
public class FraudEvaluationService implements FraudCheckPort {

    private final FraudCheckDataSource dataSource;
    private final FraudCheckHandler chain;

    public FraudEvaluationService(FraudCheckDataSource dataSource) {
        this.dataSource = dataSource;
        this.chain = buildChain();
    }

    /** The order of the checks is defined here and only here. */
    private static FraudCheckHandler buildChain() {
        FraudCheckHandler head = new AccountBlockedCheck();
        head.linkWith(new SingleLimitCheck())
                .linkWith(new DailyLimitCheck())
                .linkWith(new VelocityRuleCheck());
        return head;
    }

    /**
     * Runs inside the payment's transaction. Locking the customer first means two payments of the same
     * customer are checked one after the other, so they cannot both slip under the daily or velocity limit.
     */
    @Override
    @Transactional
    public FraudCheckResult evaluate(FraudCheckCommand command) {
        Objects.requireNonNull(command, "command cannot be null");
        if (command.customerId() != null) {
            dataSource.lockCustomer(command.customerId());
        }
        FraudCheckContext context = new FraudCheckContext(
                command.actorUserId(), command.customerId(), command.totalAmount(), Instant.now(), dataSource);
        return chain.handle(context);
    }
}
