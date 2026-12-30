package io.github.akuthan.walletledger.adapters.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.akuthan.walletledger.domain.event.DomainEvent;
import io.github.akuthan.walletledger.domain.event.TopUpCompleted;
import io.github.akuthan.walletledger.domain.event.TransferCompleted;
import io.github.akuthan.walletledger.domain.event.TransferReversed;
import io.github.akuthan.walletledger.domain.event.WithdrawalCompleted;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class DomainEventDecoder {

  private static final Map<String, Class<? extends DomainEvent>> TYPES =
      Map.of(
          TransferCompleted.class.getSimpleName(), TransferCompleted.class,
          TransferReversed.class.getSimpleName(), TransferReversed.class,
          TopUpCompleted.class.getSimpleName(), TopUpCompleted.class,
          WithdrawalCompleted.class.getSimpleName(), WithdrawalCompleted.class);

  private final ObjectMapper objectMapper;

  DomainEventDecoder(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  /**
   * @return the decoded event, or empty if the type is unknown to this version of the service
   * @throws JsonProcessingException if the type is known but the payload cannot be read
   */
  Optional<DomainEvent> decode(String eventType, String payload) throws JsonProcessingException {
    Class<? extends DomainEvent> type = TYPES.get(eventType);
    if (type == null) {
      return Optional.empty();
    }
    return Optional.of(objectMapper.readValue(payload, type));
  }
}
