package com.chungpr0.bookhub.modules.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "bookhub.sepay")
public class SepayProperties {

    /**
     * API Key configured on SePay Webhook (sent via header: Authorization: Apikey <apiKey>).
     */
    private String apiKey = "";
}
