package com.paylink.billerintegration.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paylink.billers")
public class BillerIntegrationProperties {

    private String electrocoUrl = "http://localhost:8081";
    private String electrocoApiVersion = "v1";
    private String electrocoV2Secret = "electroco-v2-secret";
    private String aquacoUrl = "http://localhost:8082";
    private String topupnetUrl = "http://localhost:8083";
    private String callbackBaseUrl = "http://localhost:8080";

    public String getElectrocoUrl() { return electrocoUrl; }
    public void setElectrocoUrl(String electrocoUrl) { this.electrocoUrl = electrocoUrl; }
    public String getElectrocoApiVersion() { return electrocoApiVersion; }
    public void setElectrocoApiVersion(String electrocoApiVersion) { this.electrocoApiVersion = electrocoApiVersion; }
    public String getElectrocoV2Secret() { return electrocoV2Secret; }
    public void setElectrocoV2Secret(String electrocoV2Secret) { this.electrocoV2Secret = electrocoV2Secret; }
    public String getAquacoUrl() { return aquacoUrl; }
    public void setAquacoUrl(String aquacoUrl) { this.aquacoUrl = aquacoUrl; }
    public String getTopupnetUrl() { return topupnetUrl; }
    public void setTopupnetUrl(String topupnetUrl) { this.topupnetUrl = topupnetUrl; }
    public String getCallbackBaseUrl() { return callbackBaseUrl; }
    public void setCallbackBaseUrl(String callbackBaseUrl) { this.callbackBaseUrl = callbackBaseUrl; }
}