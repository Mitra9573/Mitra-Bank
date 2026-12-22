package com.bank.banking_app.notification;

import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class KafkaNotificationConfig {
    @Bean
    public DefaultErrorHandler notificationErrorHandler(KafkaTemplate<String, String> kafka) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
            (record, exception) -> new TopicPartition("notification-dlt", 0));
        recoverer.setFailIfSendResultIsError(true);
        // Two retries, then DLT; never retry the financial transaction.
        return new DefaultErrorHandler(recoverer, new FixedBackOff(2000L, 2L));
    }
}
