package com.paylink.integration.hardcases;

import com.paylink.account.application.AuthService;
import com.paylink.account.application.AuthService.RegisteredCustomerResult;
import com.paylink.payment.application.PaymentService;
import com.paylink.payment.application.PaymentService.ExecutePaymentCommand;
import com.paylink.payment.application.PaymentService.PaymentExecutionResult;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.BillerGatewayPort;
import com.paylink.shared.ports.BillerGatewayPort.BillerDispatchResult;
import com.paylink.shared.ports.BillerGatewayPort.DispatchOutcome;
import com.paylink.wallet.application.TopUpService;
import com.paylink.wallet.application.WalletLedgerService;
import com.paylink.wallet.application.WalletLedgerService.WalletSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HC07_ReconciliationFlagsFailedInSettlementTest {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private TopUpService topUpService;
    @Autowired private WalletLedgerService walletLedgerService;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentJpaRepository paymentRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    @MockBean private BillerGatewayPort billerGatewayPort;

    @Test
    void failedPaymentAppearingInSettlementFileIsFlaggedWithoutInvalidTransitionAndUnknownsAreResolved() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String phone = "010" + String.format("%08d", Math.floorMod(suffix.hashCode(), 100_000_000));
        RegisteredCustomerResult customer = authService.registerCustomer(
                "Salma", "Nabil", phone,
                "salma." + suffix + "@paylink.eg", "StrongPass#2026"
        );
        topUpService.topUpWallet(
                customer.walletId(),
                customer.userId(),
                "BANK_CARD",
                Money.ofEgp("1000.00"),
                "TOPUP-HC07-" + suffix
        );

        Map<String, Object> netcoService = jdbcTemplate.queryForMap(
                """
                SELECT s.biller_id, s.service_id, s.service_code, b.biller_code
                FROM services s
                JOIN billers b ON b.biller_id = s.biller_id
                WHERE b.biller_code = 'NETCO'
                LIMIT 1
                """
        );
        UUID billerId = (UUID) netcoService.get("biller_id");
        UUID serviceId = (UUID) netcoService.get("service_id");
        String serviceCode = (String) netcoService.get("service_code");

        // 1. Failed payment (biller refused -> FAILED -> REFUNDED, hold released)
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.FAILURE, null, "422", "Account invalid"));
        PaymentExecutionResult failedExec = paymentService.executePayment(new ExecutePaymentCommand(
                "IDEMP-HC07-FAIL-" + suffix,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                serviceCode,
                null,
                PaymentChannel.APP,
                false,
                "0223456789",
                Map.of("landline_number", "0223456789"),
                Money.ofEgp("100.00")
        ));
        assertThat(failedExec.payment().getState()).isEqualTo(PaymentStatus.REFUNDED);

        // 2. Timeout payment (UNKNOWN) that WILL appear in settlement file -> should become COMPLETED
        when(billerGatewayPort.dispatchPayment(any()))
                .thenReturn(new BillerDispatchResult(DispatchOutcome.TIMEOUT, null, "504", "Gateway timeout"));
        PaymentExecutionResult unknownSettledExec = paymentService.executePayment(new ExecutePaymentCommand(
                "IDEMP-HC07-UNK1-" + suffix,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                serviceCode,
                null,
                PaymentChannel.APP,
                false,
                "0223456790",
                Map.of("landline_number", "0223456790"),
                Money.ofEgp("150.00")
        ));
        assertThat(unknownSettledExec.payment().getState()).isEqualTo(PaymentStatus.UNKNOWN);

        // 3. Timeout payment (UNKNOWN) absent from complete settlement file -> should become FAILED -> REFUNDED
        PaymentExecutionResult unknownAbsentExec = paymentService.executePayment(new ExecutePaymentCommand(
                "IDEMP-HC07-UNK2-" + suffix,
                customer.userId(),
                customer.userId(),
                null,
                billerId,
                serviceId,
                serviceCode,
                null,
                PaymentChannel.APP,
                false,
                "0223456791",
                Map.of("landline_number", "0223456791"),
                Money.ofEgp("80.00")
        ));
        assertThat(unknownAbsentExec.payment().getState()).isEqualTo(PaymentStatus.UNKNOWN);

        LocalDate settlementDate = LocalDate.now(CAIRO);
        String failedRef = failedExec.payment().getPaymentReference();
        String unknownSettledRef = unknownSettledExec.payment().getPaymentReference();
        String csvContent = String.join("\n",
                "payment_reference,biller_tx_ref,amount_egp,status",
                failedRef + ",NC-FAIL-1,100.00,SETTLED",
                unknownSettledRef + ",NC-UNK-1,150.00,SETTLED"
        );

        String requestBody = """
                {
                  "billerCode": "NETCO",
                  "fileName": "NETCO-HC07-%s.csv",
                  "settlementDate": "%s",
                  "complete": true,
                  "content": "%s"
                }
                """.formatted(suffix, settlementDate, csvContent.replace("\n", "\\n"));

        MvcResult result = mockMvc.perform(post("/api/v1/reconciliation/files")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(ReconciliationReportStatus.DISCREPANCY_FOUND.name()))
                .andExpect(jsonPath("$.mismatchedCount").value(1))
                .andExpect(jsonPath("$.resolvedUnknownCount").value(2))
                .andReturn();

        String reportId = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.reportId");

        // Verify the failed/refunded payment did NOT transition to COMPLETED and was flagged PENDING_REVIEW
        PaymentEntity persistedFailed = paymentRepository.findById(failedExec.payment().getPaymentId()).orElseThrow();
        assertThat(persistedFailed.getState()).isEqualTo(PaymentStatus.REFUNDED);

        // Verify UNKNOWN present in file became COMPLETED and UNKNOWN absent became REFUNDED
        PaymentEntity persistedUnkSettled = paymentRepository.findById(unknownSettledExec.payment().getPaymentId()).orElseThrow();
        assertThat(persistedUnkSettled.getState()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(persistedUnkSettled.getBillerTxRef()).isEqualTo("NC-UNK-1");

        PaymentEntity persistedUnkAbsent = paymentRepository.findById(unknownAbsentExec.payment().getPaymentId()).orElseThrow();
        assertThat(persistedUnkAbsent.getState()).isEqualTo(PaymentStatus.REFUNDED);

        // Only the 150.00 + 2.00 (NetCo tier <= 200 EGP) = 152.00 payment is debited from the 1000.00 wallet
        WalletSummary summary = walletLedgerService.getWalletSummary(customer.walletId());
        assertThat(summary.heldBalanceEgp()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.totalBalanceEgp()).isEqualByComparingTo(new BigDecimal("848.00"));
        assertThat(summary.availableBalanceEgp()).isEqualByComparingTo(new BigDecimal("848.00"));

        // Verify report GET endpoint contains the flagged STATUS_MISMATCH item and resolve it
        MvcResult getResult = mockMvc.perform(get("/api/v1/reconciliation/reports/" + reportId))
                .andExpect(status().isOk())
                .andReturn();
        String itemId = com.jayway.jsonpath.JsonPath.read(
                getResult.getResponse().getContentAsString(),
                "$.items[?(@.externalReference == '" + failedRef + "')].itemId"
        ).toString().replaceAll("[\\[\\]\"]", "");

        mockMvc.perform(post("/api/v1/reconciliation/items/" + itemId + "/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "resolutionNote": "Confirmed with NetCo ops that settlement line was reversed"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discrepancyType").value(DiscrepancyType.STATUS_MISMATCH.name()))
                .andExpect(jsonPath("$.status").value(ReconciliationItemStatus.RESOLVED.name()));

        mockMvc.perform(get("/api/v1/reconciliation/reports/" + reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mismatchedCount").value(0))
                .andExpect(jsonPath("$.status").value(ReconciliationReportStatus.BALANCED.name()));
    }
}
