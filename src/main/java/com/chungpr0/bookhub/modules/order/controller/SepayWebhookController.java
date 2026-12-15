package com.chungpr0.bookhub.modules.order.controller;

import com.chungpr0.bookhub.modules.order.dto.request.SepayWebhookRequest;
import com.chungpr0.bookhub.modules.order.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments/sepay")
@RequiredArgsConstructor
@Tag(name = "5. Cổng thanh toán VNPAY & SePay (Payment Gateway)", description = "Webhook tự động xác nhận chuyển khoản ngân hàng qua SePay")
public class SepayWebhookController {

    private final PaymentService paymentService;

    @PostMapping("/webhook")
    @Operation(
            summary = "PAY-04: SePay Webhook tự động xác nhận chuyển khoản",
            description = "Endpoint tiếp nhận thông báo biến động số dư từ SePay (header Authorization: Apikey <SEPAY_API_KEY>). Tự động đối chiếu mã đơn và số tiền để xác nhận thanh toán."
    )
    public ResponseEntity<Map<String, Object>> handleWebhook(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody SepayWebhookRequest request
    ) {
        boolean authorized = paymentService.processSepayWebhook(authorization, request);
        if (!authorized) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", "Invalid SePay API key"));
        }
        return ResponseEntity.ok(Map.of("success", true));
    }
}
