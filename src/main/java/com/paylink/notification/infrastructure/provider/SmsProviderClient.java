package com.paylink.notification.infrastructure.provider;

import com.paylink.notification.domain.enums.NotificationChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SmsProviderClient extends SimulatedProviderClient {

    public SmsProviderClient(@Value("${paylink.notifications.sms.simulate-failure:false}") boolean simulateFailure) {
        super(NotificationChannel.SMS, simulateFailure);
    }
}
