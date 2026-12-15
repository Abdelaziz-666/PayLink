package com.paylink.billerintegration.domain;

import com.paylink.billerintegration.infrastructure.adapter.ElectroCoAdapter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ElectroCoV2AdapterTest {

    @Test
    void shouldConvertBetweenEgpAndPiastersAccurately() {
        assertThat(ElectroCoAdapter.egpToPiasters(new BigDecimal("350.00"))).isEqualTo(35000L);
        assertThat(ElectroCoAdapter.egpToPiasters(new BigDecimal("12.75"))).isEqualTo(1275L);
        assertThat(ElectroCoAdapter.piastersToEgp(35000L)).isEqualByComparingTo("350.00");
        assertThat(ElectroCoAdapter.piastersToEgp(1275L)).isEqualByComparingTo("12.75");
    }

    @Test
    void shouldComputeDeterministicHmacSha256Signature() {
        String body = "{\"meter_id\":\"1234567890\"}";
        String sig1 = ElectroCoAdapter.signHmacSha256(body, "electroco-v2-secret");
        String sig2 = ElectroCoAdapter.signHmacSha256(body, "electroco-v2-secret");
        String sigOtherSecret = ElectroCoAdapter.signHmacSha256(body, "wrong-secret");

        assertThat(sig1).hasSize(64).isEqualTo(sig2);
        assertThat(sig1).isNotEqualTo(sigOtherSecret);
    }
}