package com.paylink.notification.api;

import com.paylink.notification.api.dto.NotificationResponse;
import com.paylink.notification.application.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lets support and console UI inspect notification states, simulate SMS outages (HC-05), and trigger retries. */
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

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<NotificationResponse>> getByUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(notificationService.findByUser(userId).stream()
                .map(NotificationResponse::from)
                .toList());
    }

    @GetMapping("/recent")
    public ResponseEntity<List<NotificationResponse>> getRecent() {
        return ResponseEntity.ok(notificationService.findRecent().stream()
                .map(NotificationResponse::from)
                .toList());
    }

    @PostMapping("/{notificationId}/retry")
    public ResponseEntity<Map<String, Object>> retryNow(@PathVariable UUID notificationId) {
        boolean delivered = notificationService.attemptDelivery(notificationId);
        return ResponseEntity.ok(Map.of("notificationId", notificationId, "delivered", delivered));
    }

    @GetMapping("/providers/sms/outage")
    public ResponseEntity<Map<String, Boolean>> getSmsOutageState() {
        return ResponseEntity.ok(Map.of("smsProviderDown", notificationService.isSmsOutageSimulated()));
    }

    @PostMapping("/providers/sms/outage")
    public ResponseEntity<Map<String, Boolean>> setSmsOutageState(@RequestParam boolean down) {
        boolean current = notificationService.setSmsOutageSimulated(down);
        return ResponseEntity.ok(Map.of("smsProviderDown", current));
    }
}