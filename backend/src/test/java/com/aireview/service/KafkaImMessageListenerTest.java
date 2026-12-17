package com.aireview.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaImMessageListenerTest {

    @Mock private MessageStreamService messageStreamService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void deliversValidEventToLocalSse() {
        KafkaImMessageListener listener =
            new KafkaImMessageListener(messageStreamService, objectMapper);
        String json = "{\"type\":\"new_message\",\"conversationId\":3}";

        listener.onMessage(new ConsumerRecord<>("im-dm-events", 0, 0L, "7", json));

        verify(messageStreamService).deliverToLocal(7L, json);
    }

    @Test
    void ignoresInvalidKeyOrPayload() {
        KafkaImMessageListener listener =
            new KafkaImMessageListener(messageStreamService, objectMapper);

        listener.onMessage(new ConsumerRecord<>("im-dm-events", 0, 0L, "not-a-number", "{}"));
        listener.onMessage(new ConsumerRecord<>("im-dm-events", 0, 1L, "7", "not-json"));
        listener.onMessage(new ConsumerRecord<>("im-dm-events", 0, 2L, "7", null));

        verifyNoInteractions(messageStreamService);
    }
}
