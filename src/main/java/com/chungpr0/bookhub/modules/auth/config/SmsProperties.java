package com.chungpr0.bookhub.modules.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "bookhub.sms")
public class SmsProperties {

    /**
     * Optional Discord Webhook URL for delivering OTP notifications in demo/staging environments.
     * Leave empty to log OTP codes to application logs only.
     */
    private String discordWebhookUrl = "";

    /**
     * HTTP connect & request timeout in seconds for webhook delivery. Default: 5s.
     */
    private int webhookTimeoutSeconds = 5;
}
