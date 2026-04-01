package com.uber.Uber.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.apache.kafka.clients.admin.NewTopic;

@Configuration
public class KafkaTopicConfig {

    @Value("${kafka.topics.driver-location}")
    private String driverLocationTopic;

    @Value("${kafka.topics.ride-requests}")
    private String rideRequestTopic;

    @Value("${kafka.topics.ride-status}")
    private String rideStatusTopic;

    @Value("${kafka.topics.notifications}")
    private String notificationsTopic;

    @Bean
    public NewTopic driverLocationTopic() {
        return TopicBuilder.name(driverLocationTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic rideRequestTopic() {
        return TopicBuilder.name(rideRequestTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic rideStatusTopic() {
        return TopicBuilder.name(rideStatusTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder.name(notificationsTopic)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
