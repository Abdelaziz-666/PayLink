package com.paylink.billercatalog.domain;

import com.paylink.billercatalog.domain.enums.CatalogEnums.BillerProtocol;
import com.paylink.billercatalog.domain.enums.CatalogEnums.FeeModelType;
import com.paylink.billercatalog.domain.enums.CatalogEnums.FieldDataType;
import com.paylink.billercatalog.domain.enums.CatalogEnums.ResponseMode;
import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.ServiceInputField;
import com.paylink.shared.domain.enums.SharedEnums.BillerCategory;
import com.paylink.shared.domain.vo.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BillerCatalogDomainTest {

    @Test
    void shouldRejectAsyncBillerWithoutCallbackSupport() {
        assertThatThrownBy(() -> new Biller(
                null, "TOPUPNET", "TopUpNet", BillerCategory.MOBILE_TOPUP,
                BillerProtocol.REST_JSON, ResponseMode.ASYNCHRONOUS, false,
                10, 30, true
        ))
                .isInstanceOf(BillerCatalogException.class)
                .hasMessageContaining("must support callbacks");
    }

    @Test
    void shouldDisableAndThrowWhenAssertingActive() {
        Biller biller = new Biller(
                null, "electroco", "ElectroCo", BillerCategory.ELECTRICITY,
                BillerProtocol.REST_JSON, ResponseMode.IMMEDIATE, false,
                10, 30, true
        );
        assertThat(biller.getBillerCode()).isEqualTo("ELECTROCO");

        biller.disable();
        assertThat(biller.isActive()).isFalse();
        assertThatThrownBy(biller::assertActive)
                .isInstanceOf(BillerCatalogException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    void shouldValidateServiceInputFieldsUsingRegex() {
        UUID serviceId = UUID.randomUUID();
        ServiceInputField meterField = new ServiceInputField(
                null, serviceId, "meter_number", "Electricity Meter Number",
                FieldDataType.NUMERIC, "^[0-9]{8,14}$", true
        );

        BillerService service = new BillerService(
                serviceId, UUID.randomUUID(), "ELEC_POSTPAID", "Electricity Bill",
                FeeModelType.FIXED, true, Money.ofEgp("5.00"), Money.ofEgp("10000.00"),
                new BigDecimal("2.5000"), Money.ofEgp("2.50"), true,
                List.of(meterField), List.of()
        );

        service.validateInputPayload(Map.of("meter_number", "1234567890"));

        assertThatThrownBy(() -> service.validateInputPayload(Map.of("meter_number", "ABC12")))
                .isInstanceOf(BillerCatalogException.class)
                .hasMessageContaining("Invalid format");

        assertThatThrownBy(() -> service.validateInputPayload(Map.of()))
                .isInstanceOf(BillerCatalogException.class)
                .hasMessageContaining("Missing required field");
    }

    @Test
    void shouldRejectAmountOutsideServiceMinMaxBounds() {
        BillerService service = new BillerService(
                null, UUID.randomUUID(), "ELEC_POSTPAID", "Electricity Bill",
                FeeModelType.FIXED, true, Money.ofEgp("5.00"), Money.ofEgp("10000.00"),
                new BigDecimal("2.5000"), Money.ofEgp("2.50"), true,
                List.of(), List.of()
        );

        service.validatePaymentAmount(Money.ofEgp("350.00"));

        assertThatThrownBy(() -> service.validatePaymentAmount(Money.ofEgp("2.00")))
                .isInstanceOf(BillerCatalogException.class)
                .hasMessageContaining("outside allowed range");
    }
}
