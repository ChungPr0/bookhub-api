package com.chungpr0.bookhub.modules.auth;

import com.chungpr0.bookhub.common.enums.OtpPurpose;
import com.chungpr0.bookhub.modules.auth.config.SmsProperties;
import com.chungpr0.bookhub.modules.auth.service.impl.MockSmsServiceImpl;
import com.chungpr0.bookhub.security.JwtProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@DisplayName("MockSmsServiceImpl - Discord OTP Webhook Tests")
class MockSmsServiceTest {

    @Test
    @DisplayName("Should skip webhook delivery cleanly when URL is blank")
    void sendOtp_WhenWebhookBlank_DoesNotThrow() {
        SmsProperties smsProperties = new SmsProperties();
        smsProperties.setDiscordWebhookUrl("");

        MockSmsServiceImpl service = new MockSmsServiceImpl(
                smsProperties,
                new JwtProperties(),
                new ObjectMapper()
        );

        assertThatCode(() -> service.sendOtp("0988888888", "654321", OtpPurpose.REGISTER))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should POST formatted Discord embed payload when webhook URL is configured")
    void sendOtp_WhenWebhookConfigured_PostsEmbedPayload() throws Exception {
        AtomicReference<String> receivedBody = new AtomicReference<>();
        AtomicReference<String> receivedContentType = new AtomicReference<>();
        AtomicInteger callCount = new AtomicInteger(0);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/webhook", exchange -> {
            callCount.incrementAndGet();
            receivedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();

        try {
            SmsProperties smsProperties = new SmsProperties();
            smsProperties.setDiscordWebhookUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/webhook");
            smsProperties.setWebhookTimeoutSeconds(3);

            MockSmsServiceImpl service = new MockSmsServiceImpl(
                    smsProperties,
                    new JwtProperties(),
                    new ObjectMapper()
            );

            service.sendOtp("0988888888", "123456", OtpPurpose.REGISTER);

            assertThat(callCount.get()).isEqualTo(1);
            assertThat(receivedContentType.get()).contains("application/json");
            assertThat(receivedBody.get())
                    .contains("BookHub OTP")
                    .contains("0988888888")
                    .contains("123456")
                    .contains("Đăng ký tài khoản");
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Should not throw when Discord webhook returns HTTP 500")
    void sendOtp_WhenWebhookFails_HandlesGracefully() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/webhook-fail", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();

        try {
            SmsProperties smsProperties = new SmsProperties();
            smsProperties.setDiscordWebhookUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/webhook-fail");
            smsProperties.setWebhookTimeoutSeconds(3);

            MockSmsServiceImpl service = new MockSmsServiceImpl(
                    smsProperties,
                    new JwtProperties(),
                    new ObjectMapper()
            );

            assertThatCode(() -> service.sendOtp("0977777777", "999888", OtpPurpose.RESET_PASSWORD))
                    .doesNotThrowAnyException();
        } finally {
            server.stop(0);
        }
    }
}
