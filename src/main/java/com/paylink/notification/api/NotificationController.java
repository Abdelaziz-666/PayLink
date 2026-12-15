package com.paylink.notification.api;

import com.paylink.notification.api.dto.NotificationResponse;
import com.paylink.notification.application.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Read-only: lets support see how each notification of a payment was delivered. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/payments/{paymentId}")
    public ResponseEntity<List<NotificationResponse>> getByPayment(@PathVariable UUID paymentId) {
        return ResponseEntity.ok(notificationService.findByPayment(paymentId).stream()
                .map(NotificationResponse::from)
                .toList());
    }
}
