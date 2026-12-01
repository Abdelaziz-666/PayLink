
package com.paylink.integration.api;

import com.paylink.account.application.AccountBlockService;
import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredAgentResult;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.enums.SharedEnums.VerificationLevel;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import com.paylink.wallet.application.RefundService;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.domain.enums.RefundStatus;
import com.paylink.wallet.infrastructure.persistence.RefundRequestEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountWalletApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private AccountBlockService blockService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private RefundService refundService;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate txTemplate;

    @Test
    void endToEndAccountUpgradeBlockAndWalletRefundFlow() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Generate valid 11-digit Egyptian mobile numbers
        String phone = "012" + String.format(
                "%08d",
                Math.floorMod(suffix.hashCode(), 100_000_000)
        );

        String agentPhone = "015" + String.format(
                "%08d",
                Math.floorMod((suffix + "agent").hashCode(), 100_000_000)
        );

        String email = "ali." + suffix + "@paylink.eg";

        // 1. Register Customer via REST API
        mockMvc.perform(post("/api/v1/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Ali",
                                  "lastName": "Kamel",
                                  "phoneNumber": "%s",
                                  "email": "%s",
                                  "password": "Password#123"
                                }
                                """.formatted(phone, email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationLevel").value("BASIC"))
                .andExpect(jsonPath("$.dailyLimitEgp").value(5000.00));

        var auth = authService.authenticate(email, "Password#123");
        UUID customerId = auth.userId();
        UUID customerWalletId = walletLedgerService.getActiveCustomerWalletId(customerId);

        // 2. Top-up Wallet via REST API
        mockMvc.perform(post("/api/v1/wallets/{walletId}/top-ups", customerWalletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "initiatedByUserId": "%s",
                                  "fundingChannel": "BANK_CARD",
                                  "amountEgp": 1000.00,
                                  "externalReference": "EXT-%s"
                                }
                                """.formatted(customerId, suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 3. Evaluate Verification Upgrade via REST API
        mockMvc.perform(post("/api/v1/accounts/customers/{customerId}/evaluate-upgrade", customerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "completedPaymentsCount": 5,
                                  "allCompletedViaMobileApp": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upgraded").value(true))
                .andExpect(jsonPath("$.verificationLevel").value(VerificationLevel.VERIFIED.name()))
                .andExpect(jsonPath("$.dailyLimitEgp").value(30000.00));

        // 4. Block & Unblock Account
        blockService.blockUser(customerId, null, "VELOCITY_RULE", "5 attempts in 60s", 10);
        assertThat(blockService.isUserBlocked(customerId)).isTrue();
        blockService.unblockUser(customerId, customerId);
        assertThat(blockService.isUserBlocked(customerId)).isFalse();

        // 5. Agent Commission + Approved Refund Reversal Flow
        RegisteredAgentResult agent = authService.registerAgent(
                "Tarek",
                "Agent",
                agentPhone,
                "agent." + suffix + "@paylink.eg",
                "AgentPass#123",
                "TERM-" + suffix
        );

        topUpService.topUpWallet(
                agent.floatWalletId(),
                agent.userId(),
                "BANK_TRANSFER",
                Money.ofEgp("2000.00"),
                "FLOAT-" + suffix
        );

        UUID holdId = walletLedgerService.placeHold(
                agent.floatWalletId(),
                Money.ofEgp("202.50"),
                "PAY-REF-" + suffix,
                "IDEMP-REF-" + suffix
        );

        UUID paymentId = UUID.randomUUID();

        txTemplate.executeWithoutResult(status -> {
            entityManager.createNativeQuery("""
                    INSERT INTO payments (
                        payment_id,
                        payment_reference,
                        idempotency_key,
                        request_hash,
                        customer_id,
                        initiated_by_user_id,
                        agent_id,
                        funding_wallet_id,
                        hold_id,
                        biller_id,
                        service_id,
                        channel,
                        is_cash_collected,
                        biller_account_ref,
                        principal_amount_egp,
                        fee_amount_egp,
                        commission_amount_egp,
                        total_amount_egp,
                        state
                    )
                    VALUES (
                        :pid,
                        :pref,
                        :ik,
                        'hash',
                        :cid,
                        :aid,
                        :aid,
                        :fwid,
                        :hid,
                        '11111111-1111-1111-1111-111111111101',
                        '22222222-2222-2222-2222-222222222201',
                        'AGENT_TERMINAL',
                        true,
                        '12345678',
                        200.00,
                        2.50,
                        1.00,
                        202.50,
                        'FUNDS_HELD'
                    )
                    """)
                    .setParameter("pid", paymentId)
                    .setParameter("pref", "PAY-REF-" + suffix)
                    .setParameter("ik", "IDEMP-REF-" + suffix)
                    .setParameter("cid", customerId)
                    .setParameter("aid", agent.userId())
                    .setParameter("fwid", agent.floatWalletId())
                    .setParameter("hid", holdId)
                    .executeUpdate();
        });

        walletLedgerService.captureHold(
                holdId,
                paymentId,
                Money.ofEgp("200.00"),
                Money.ofEgp("2.50"),
                agent.userId(),
                Money.ofEgp("1.00"),
                "PAY-REF-" + suffix
        );

        PaymentSummary summary = new PaymentSummary(
                paymentId,
                "PAY-REF-" + suffix,
                customerId,
                agent.userId(),
                PaymentStatus.COMPLETED,
                Money.ofEgp("200.00"),
                Money.ofEgp("1.00")
        );

        RefundRequestEntity refundReq = refundService.createRefundRequestFromSummary(
                summary,
                customerId,
                "Duplicate bill payment"
        );

        mockMvc.perform(post("/api/v1/refunds/{refundId}/approve", refundReq.getRefundId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supportUserId": "%s",
                                  "reviewNote": "Verified duplicate charge",
                                  "paymentReference": "PAY-REF-%s",
                                  "agentId": "%s"
                                }
                                """.formatted(customerId, suffix, agent.userId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(RefundStatus.APPROVED.name()));

        // Verify all wallets match their append-only ledger entries
        mockMvc.perform(get("/api/v1/wallets/{walletId}/verify-ledger", customerWalletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledgerBalanced").value(true));

        assertThat(walletLedgerService.verifyWalletMatchesLedger(agent.floatWalletId())).isTrue();
        assertThat(walletLedgerService.verifyWalletMatchesLedger(agent.commissionWalletId())).isTrue();
    }
}
