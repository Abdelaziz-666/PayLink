package com.paylink.integration.hardcases;

import com.paylink.billerintegration.domain.repository.BillerCallbackRepository;
import com.paylink.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class HC06_DuplicateAsyncCallbackIgnoredTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillerCallbackRepository callbackRepository;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Test
    void duplicateTopUpNetCallbackShouldBeIgnoredIdempotently() throws Exception {
        String eventId = "TUN-EVT-HC06-" + UUID.randomUUID();
        String paymentRef = "PAY-HC06-" + UUID.randomUUID().toString().substring(0, 8);

        String payload = """
                {
                  "eventId": "%s",
                  "paymentReference": "%s",
                  "providerRef": "TUN-TX-HC06-1",
                  "status": "SUCCESS",
                  "reason": "Mobile recharge completed"
                }
                """.formatted(eventId, paymentRef);

        mockMvc.perform(post("/api/v1/callbacks/topupnet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.duplicate").value(false));

        mockMvc.perform(post("/api/v1/callbacks/topupnet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"))
                .andExpect(jsonPath("$.duplicate").value(true));

        assertThat(callbackRepository.existsByExternalEventId(eventId)).isTrue();

        long publishedEvents = applicationEvents.stream(DomainEvent.ExternalPaymentResolutionEvent.class)
                .filter(e -> paymentRef.equals(e.paymentReference()))
                .count();
        assertThat(publishedEvents).isEqualTo(1);
    }
}