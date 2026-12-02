package com.paylink.integration.api;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredAgentResult;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.domain.enums.RefundStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WalletOperationsApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate txTemplate;
    @MockBean private PaymentLookupPort paymentLookupPort;

    @Test
    void shouldExecuteAgentFloatReplenishmentCashTopUpCommissionSettlementAndRefundRejection() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String customerPhone = "011" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        String agentPhone = "010" + String.format("%08d", Math.floorMod((suffix + "agt").hashCode(), 100_000_000));

        RegisteredCustomerResult customer = authService.registerCustomer(
                "Nour", "Hassan", customerPhone,
                "nour." + suffix + "@paylink.eg", "Pass#1234"
        );
        RegisteredAgentResult agent = authService.registerAgent(
                "Karim", "Adel", agentPhone,
                "karim." + suffix + "@paylink.eg", "Agent#1234", "TERM-OPS-" + suffix
        );

        // 1. Replenish Agent Float via REST API (1000.00 EGP)
        mockMvc.perform(post("/api/v1/wallets/agents/{agentId}/float/replenish", agent.userId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "initiatedByUserId": "%s",
                                  "fundingChannel": "BANK_TRANSFER",
                                  "amountEgp": 1000.00,
                                  "externalReference": "REPL-%s"
                                }
                                """.formatted(agent.userId(), suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.walletId").value(agent.floatWalletId().toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 2. Agent Cash Top-Up to Customer Wallet (400.00 EGP) -> deducts from Agent Float
        mockMvc.perform(post("/api/v1/wallets/{walletId}/top-ups", customer.walletId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "initiatedByUserId": "%s",
                                  "fundingChannel": "AGENT_CASH",
                                  "amountEgp": 400.00,
                                  "externalReference": "CASH-%s"
                                }
                                """.formatted(agent.userId(), suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fundingChannel").value("AGENT_CASH"))
                .andExpect(jsonPath("$.amountEgp").value(400.00));

        assertThat(walletLedgerService.getWalletSummary(customer.walletId()).availableBalanceEgp())
                .isEqualByComparingTo(new BigDecimal("400.00"));
        assertThat(walletLedgerService.getWalletSummary(agent.floatWalletId()).availableBalanceEgp())
                .isEqualByComparingTo(new BigDecimal("600.00"));
        // 3. Agent Cash Top-Up exceeding remaining float (700.00 > 600.00) -> 409 Conflict
        mockMvc.perform(post("/api/v1/wallets/{walletId}/top-ups", customer.walletId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "initiatedByUserId": "%s",
                                  "fundingChannel": "AGENT_CASH",
                                  "amountEgp": 700.00,
                                  "externalReference": "CASH-OVER-%s"
                                }
                                """.formatted(agent.userId(), suffix)))
                .andExpect(status().isConflict());

        // 4. Simulate completed agent payment to earn 10.00 EGP commission, then settle 6.00 EGP via REST API
        String paymentRef = "PAY-OPS-" + suffix;
        UUID holdId = walletLedgerService.placeHold(
                agent.floatWalletId(), Money.ofEgp("205.00"), paymentRef, "IDEMP-OPS-" + suffix
        );
        UUID paymentId = UUID.randomUUID();
        txTemplate.executeWithoutResult(st -> {
            entityManager.createNativeQuery("""
                    INSERT INTO payments (
                        payment_id, payment_reference, idempotency_key, request_hash,
                        customer_id, initiated_by_user_id, agent_id, funding_wallet_id, hold_id,
                        biller_id, service_id, channel, is_cash_collected, biller_account_ref,
                        principal_amount_egp, fee_amount_egp, commission_amount_egp, total_amount_egp, state
                    )
                    VALUES (
                        :pid, :pref, :ik, 'hash',
                        :cid, :aid, :aid, :fwid, :hid,
                        '11111111-1111-1111-1111-111111111101', '22222222-2222-2222-2222-222222222201',
                        'AGENT_TERMINAL', true, '99887766',
                        200.00, 5.00, 10.00, 205.00, 'COMPLETED'
                    )
                    """)
                    .setParameter("pid", paymentId)
                    .setParameter("pref", paymentRef)
                    .setParameter("ik", "IDEMP-OPS-" + suffix)
                    .setParameter("cid", customer.userId())
                    .setParameter("aid", agent.userId())
                    .setParameter("fwid", agent.floatWalletId())
                    .setParameter("hid", holdId)
                    .executeUpdate();
        });

        walletLedgerService.captureHold(
                holdId, paymentId, Money.ofEgp("200.00"), Money.ofEgp("5.00"),
                agent.userId(), Money.ofEgp("10.00"), paymentRef
        );

        mockMvc.perform(post("/api/v1/wallets/agents/{agentId}/commission/settle", agent.userId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "initiatedByUserId": "%s",
                                  "amountEgp": 6.00,
                                  "externalReference": "SETTLE-%s"
                                }
                                """.formatted(agent.userId(), suffix)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentId").value(agent.userId().toString()))
                .andExpect(jsonPath("$.settledAmountEgp").value(6.00))
                .andExpect(jsonPath("$.remainingCommissionBalanceEgp").value(4.00));

        // 5. Stub PaymentLookupPort, create Refund Request via REST API & Reject it
        when(paymentLookupPort.findByReference(paymentRef)).thenReturn(Optional.of(
                new PaymentSummary(
                        paymentId, paymentRef, customer.userId(), agent.userId(),
                        PaymentStatus.COMPLETED, Money.ofEgp("200.00"), Money.ofEgp("10.00")
                )
        ));

        mockMvc.perform(post("/api/v1/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentReference": "%s",
                                  "requestedByUserId": "%s",
                                  "reason": "Customer requested cancellation after confirmation"
                                }
                                """.formatted(paymentRef, customer.userId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentReference").value(paymentRef))
                .andExpect(jsonPath("$.agentId").value(agent.userId().toString()))
                .andExpect(jsonPath("$.status").value(RefundStatus.PENDING.name()));

        String listJson = mockMvc.perform(get("/api/v1/refunds/customer/{customerId}", customer.userId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paymentReference").value(paymentRef))
                .andReturn().getResponse().getContentAsString();

        String refundId = listJson.split("\"refundId\":\"")[1].split("\"")[0];

        mockMvc.perform(post("/api/v1/refunds/{refundId}/reject", refundId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supportUserId": "%s",
                                  "reviewNote": "Biller confirmed service already delivered"
                                }
                                """.formatted(customer.userId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(RefundStatus.REJECTED.name()))
                .andExpect(jsonPath("$.reviewNote").value("Biller confirmed service already delivered"));

        // 6. Verify ledger reconciliation across all 3 wallets
        mockMvc.perform(get("/api/v1/wallets/{walletId}/verify-ledger", customer.walletId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledgerBalanced").value(true));
        mockMvc.perform(get("/api/v1/wallets/{walletId}/verify-ledger", agent.floatWalletId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledgerBalanced").value(true));
        mockMvc.perform(get("/api/v1/wallets/{walletId}/verify-ledger", agent.commissionWalletId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledgerBalanced").value(true));
    }
}