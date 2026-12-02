package com.paylink.payment.application.command;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class PaymentCommandExecutor {

    private final AtomicLong executedCount = new AtomicLong(0);

    public void execute(PaymentCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("PaymentCommand must not be null");
        }
        command.execute();
        executedCount.incrementAndGet();
    }

    public long getExecutedCommandCount() {
        return executedCount.get();
    }
}