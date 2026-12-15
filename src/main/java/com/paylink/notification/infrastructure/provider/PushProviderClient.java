package com.paylink.notification.infrastructure.provider;

import com.paylink.notification.domain.enums.NotificationChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PushProviderClient extends SimulatedProviderClient {

    public PushProviderClient(@Value("${paylink.notifications.push.simulate-failure:false}") boolean simulateFailure) {
        super(NotificationChannel.PUSH, simulateFailure);
    }
}
