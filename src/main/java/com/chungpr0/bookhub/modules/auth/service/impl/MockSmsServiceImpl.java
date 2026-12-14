package com.chungpr0.bookhub.modules.auth.service.impl;

import com.chungpr0.bookhub.common.enums.OtpPurpose;
import com.chungpr0.bookhub.modules.auth.config.SmsProperties;
import com.chungpr0.bookhub.modules.auth.service.SmsService;
import com.chungpr0.bookhub.security.JwtProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class MockSmsServiceImpl implements SmsService {

    private static final int COLOR_REGISTER = 0x2563EB;
    private static final int COLOR_RESET_PASSWORD = 0xF59E0B;

    private final SmsProperties smsProperties;
    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public MockSmsServiceImpl(
            SmsProperties smsProperties,
            JwtProperties jwtProperties,
            ObjectMapper objectMapper
    ) {
        this(
                smsProperties,
                jwtProperties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(Math.max(1, smsProperties.getWebhookTimeoutSeconds())))
                        .build()
        );
    }

    MockSmsServiceImpl(
            SmsProperties smsProperties,
            JwtProperties jwtProperties,
            ObjectMapper objectMapper,
            HttpClient httpClient
    ) {
        this.smsProperties = smsProperties;
        this.jwtProperties = jwtProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Override
    public void sendOtp(String phone, String otpCode, OtpPurpose purpose) {
        log.info("Sending SMS OTP to [{}] for purpose [{}]: {}", phone, purpose, otpCode);
        deliverToDiscordWebhookIfConfigured(phone, otpCode, purpose);
    }

    private void deliverToDiscordWebhookIfConfigured(String phone, String otpCode, OtpPurpose purpose) {
        String webhookUrl = smsProperties.getDiscordWebhookUrl();
        if (!StringUtils.hasText(webhookUrl)) {
            return;
        }

        String trimmedUrl = webhookUrl.trim();
        if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
            log.warn("Ignoring invalid Discord webhook URL (must start with http:// or https://)");
            return;
        }

        try {
            String payload = buildDiscordPayload(phone, otpCode, purpose);
            int timeoutSeconds = Math.max(1, smsProperties.getWebhookTimeoutSeconds());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(trimmedUrl))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "BookHub-API/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Discord OTP webhook returned HTTP {} for purpose [{}]", response.statusCode(), purpose);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Discord OTP webhook delivery interrupted: {}", ex.getMessage());
        } catch (Exception ex) {
            log.warn("Failed to deliver OTP to Discord webhook: {}", ex.getMessage());
        }
    }

    private String buildDiscordPayload(String phone, String otpCode, OtpPurpose purpose) throws Exception {
        String purposeLabel = purpose == OtpPurpose.RESET_PASSWORD
                ? "Khôi phục mật khẩu"
                : "Đăng ký tài khoản";
        int embedColor = purpose == OtpPurpose.RESET_PASSWORD
                ? COLOR_RESET_PASSWORD
                : COLOR_REGISTER;

        long expiresSeconds = jwtProperties.getOtpExpirationSeconds();
        String expiryText = expiresSeconds % 60 == 0
                ? (expiresSeconds / 60) + " phút"
                : expiresSeconds + " giây";

        Map<String, Object> embed = new LinkedHashMap<>();
        embed.put("title", "🔐 BookHub — Mã xác thực OTP");
        embed.put("color", embedColor);
        embed.put("fields", List.of(
                Map.of("name", "Số điện thoại", "value", "`" + phone + "`", "inline", true),
                Map.of("name", "Mục đích", "value", purposeLabel, "inline", true),
                Map.of("name", "Mã OTP", "value", "**`" + otpCode + "`**", "inline", false),
                Map.of("name", "Hiệu lực", "value", expiryText, "inline", true)
        ));
        embed.put("footer", Map.of("text", "BookHub API • Thông báo OTP tự động"));
        embed.put("timestamp", Instant.now().toString());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", "BookHub OTP");
        payload.put("embeds", List.of(embed));

        return objectMapper.writeValueAsString(payload);
    }
}
