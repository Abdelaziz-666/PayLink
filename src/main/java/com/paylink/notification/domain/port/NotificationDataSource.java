package com.paylink.notification.domain.port;

import java.util.Optional;
import java.util.UUID;

/** Reads the few facts the notification module needs from the account and payment data. */
public interface NotificationDataSource {

    Optional<RecipientContacts> findContacts(UUID userId);

    /** Name of the service the payment was for (for example "Monthly Water Bill"). */
    Optional<String> findServiceName(UUID paymentId);

    record RecipientContacts(String phoneNumber, String email) {}
}
