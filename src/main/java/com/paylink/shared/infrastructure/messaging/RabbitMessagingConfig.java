package com.paylink.shared.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for Phase 2 event-driven evolution (Notifications & Reconciliation).
 * Activated when paylink.messaging.broker-enabled=true (default in Docker Compose).
 */
@Configuration
@ConditionalOnProperty(name = "paylink.messaging.broker-enabled", havingValue = "true")
public class RabbitMessagingConfig {

    public static final String EVENTS_EXCHANGE = "paylink.events";
    public static final String DLX_EXCHANGE = "paylink.events.dlx";

    public static final String NOTIFICATIONS_QUEUE = "paylink.notifications.queue";
    public static final String NOTIFICATIONS_DLQ = "paylink.notifications.dlq";

    public static final String RECONCILIATION_REQUESTS_QUEUE = "paylink.reconciliation.requests.queue";
    public static final String RECONCILIATION_EVENTS_QUEUE = "paylink.reconciliation.events.queue";
    public static final String RECONCILIATION_DLQ = "paylink.reconciliation.dlq";

    public static final String ROUTING_PAYMENT_OUTCOME = "payment.outcome";
    public static final String ROUTING_RECON_REQUESTED = "reconciliation.requested";
    public static final String ROUTING_RECON_COMPLETED = "reconciliation.completed";

    @Bean
    public TopicExchange paylinkEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange paylinkDeadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationsQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", NOTIFICATIONS_DLQ)
                .build();
    }

    @Bean
    public Queue notificationsDlq() {
        return QueueBuilder.durable(NOTIFICATIONS_DLQ).build();
    }

    @Bean
    public Queue reconciliationRequestsQueue() {
        return QueueBuilder.durable(RECONCILIATION_REQUESTS_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RECONCILIATION_DLQ)
                .build();
    }

    @Bean
    public Queue reconciliationEventsQueue() {
        return QueueBuilder.durable(RECONCILIATION_EVENTS_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RECONCILIATION_DLQ)
                .build();
    }

    @Bean
    public Queue reconciliationDlq() {
        return QueueBuilder.durable(RECONCILIATION_DLQ).build();
    }

    @Bean
    public Binding notificationsBinding(Queue notificationsQueue, TopicExchange paylinkEventsExchange) {
        return BindingBuilder.bind(notificationsQueue).to(paylinkEventsExchange).with(ROUTING_PAYMENT_OUTCOME);
    }

    @Bean
    public Binding notificationsDlqBinding(Queue notificationsDlq, DirectExchange paylinkDeadLetterExchange) {
        return BindingBuilder.bind(notificationsDlq).to(paylinkDeadLetterExchange).with(NOTIFICATIONS_DLQ);
    }

    @Bean
    public Binding reconciliationRequestsBinding(Queue reconciliationRequestsQueue, TopicExchange paylinkEventsExchange) {
        return BindingBuilder.bind(reconciliationRequestsQueue).to(paylinkEventsExchange).with(ROUTING_RECON_REQUESTED);
    }

    @Bean
    public Binding reconciliationEventsBinding(Queue reconciliationEventsQueue, TopicExchange paylinkEventsExchange) {
        return BindingBuilder.bind(reconciliationEventsQueue).to(paylinkEventsExchange).with(ROUTING_RECON_COMPLETED);
    }

    @Bean
    public Binding reconciliationDlqBinding(Queue reconciliationDlq, DirectExchange paylinkDeadLetterExchange) {
        return BindingBuilder.bind(reconciliationDlq).to(paylinkDeadLetterExchange).with(RECONCILIATION_DLQ);
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}