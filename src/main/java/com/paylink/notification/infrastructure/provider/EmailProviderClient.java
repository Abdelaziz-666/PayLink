package com.paylink.notification.infrastructure.provider;

import com.paylink.notification.domain.enums.NotificationChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class EmailProviderClient extends SimulatedProviderClient {

    public EmailProviderClient(@Value("${paylink.notifications.email.simulate-failure:false}") boolean simulateFailure) {
        super(NotificationChannel.EMAIL, simulateFailure);
    }
}
