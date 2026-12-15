package com.paylink.billerintegration.infrastructure.config;

import com.paylink.billerintegration.domain.adapter.BillerAdapter;
import com.paylink.billerintegration.domain.adapter.BillerAdapterFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableConfigurationProperties(BillerIntegrationProperties.class)
public class BillerIntegrationConfig {

    @Bean
    public BillerAdapterFactory billerAdapterFactory(List<BillerAdapter> adapters) {
        return new BillerAdapterFactory(adapters);
    }

    public static RestClient buildRestClient(String baseUrl, int timeoutSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(Math.min(timeoutSeconds, 5)));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}