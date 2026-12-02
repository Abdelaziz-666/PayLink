package com.paylink.payment.application.command;

public interface PaymentCommand {

    String commandName();

    void execute();
}