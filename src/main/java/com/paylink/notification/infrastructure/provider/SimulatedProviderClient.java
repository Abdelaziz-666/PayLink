package com.paylink.notification.infrastructure.provider;

import com.paylink.notification.domain.enums.NotificationChannel;
import com.paylink.notification.domain.port.NotificationProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stand-in for a real SMS/email/push gateway: it only logs the message.
 * Setting simulateFailure to true makes every send throw, to test the retry flow
 * (for example paylink.notifications.sms.simulate-failure=true to simulate an SMS outage).
 */
abstract class SimulatedProviderClient implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(SimulatedProviderClient.class);

    private final NotificationChannel channel;
    private final boolean simulateFailure;

    SimulatedProviderClient(NotificationChannel channel, boolean simulateFailure) {
        this.channel = channel;
        this.simulateFailure = simulateFailure;
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(DeliveryRequest request) {
        if (simulateFailure) {
            throw new IllegalStateException(channel + " provider is unavailable (simulated outage)");
        }
        log.info("[{}] to {}: {}", channel, request.recipientContact(), request.body());
    }
}
