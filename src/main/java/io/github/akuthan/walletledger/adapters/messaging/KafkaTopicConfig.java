package io.github.akuthan.walletledger.adapters.messaging;

import io.github.akuthan.walletledger.config.WalletProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
class KafkaTopicConfig {

  @Bean
  NewTopic walletEventsTopic(WalletProperties properties) {
    return TopicBuilder.name(properties.outbox().topic()).partitions(3).replicas(1).build();
  }
}
