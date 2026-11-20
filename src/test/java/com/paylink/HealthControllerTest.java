package com.paylink;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HealthControllerTest {

    @Test
    void healthEndpointReturnsUpStatus() {
        HealthController controller = new HealthController();
        Map<String, String> response = controller.health();
        assertThat(response.get("status")).isEqualTo("UP");
    }
}