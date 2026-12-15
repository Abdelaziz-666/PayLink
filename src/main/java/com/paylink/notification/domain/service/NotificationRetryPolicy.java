package com.paylink.notification.domain.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * When to try again. Plain Java class (no Spring), like the other domain services of the project.
 *
 * Retry rule (US #23): the initial attempt plus 3 retries. After the 3rd retry fails the notification
 * becomes UNDELIVERED and goes to the recovery queue, where it is tried again later at a random time
 * so queued messages are not all sent at once (US #22 Scenario 4).
 *
 * ASSUMPTIONS (not in the docs, confirm with the team): retry delays of 1, 5 and 15 minutes; recovery
 * attempts every 30 minutes plus up to 10 random minutes; at most 5 recovery attempts.
 */
public class NotificationRetryPolicy {

    public static final int MAX_RETRIES = 3;
    public static final int MAX_RECOVERY_ATTEMPTS = 5;

    private static final List<Duration> RETRY_DELAYS = List.of(
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));
    private static final Duration RECOVERY_BASE_DELAY = Duration.ofMinutes(30);
    private static final long RECOVERY_MAX_JITTER_SECONDS = Duration.ofMinutes(10).toSeconds();

    private final Random random;

    public NotificationRetryPolicy(Random random) {
        this.random = Objects.requireNonNull(random, "random cannot be null");
    }

    /** Delay before retry number 1, 2 or 3. */
    public Duration retryDelay(int retryNumber) {
        if (retryNumber < 1 || retryNumber > MAX_RETRIES) {
            throw new IllegalArgumentException("retryNumber must be between 1 and " + MAX_RETRIES);
        }
        return RETRY_DELAYS.get(retryNumber - 1);
    }

    /** When to try an undelivered notification again: base delay plus a random spread. */
    public Instant nextRecoveryTime(Instant now) {
        long jitterSeconds = (long) (random.nextDouble() * RECOVERY_MAX_JITTER_SECONDS);
        return now.plus(RECOVERY_BASE_DELAY).plusSeconds(jitterSeconds);
    }
}
