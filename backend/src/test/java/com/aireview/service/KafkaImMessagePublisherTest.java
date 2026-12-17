package com.aireview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aireview.dto.MessageEvent;
import com.aireview.dto.MessageVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

@ExtendWith(MockitoExtension.class)
class KafkaImMessagePublisherTest {

    @Mock private KafkaTemplate<String, String> kafka;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void publishUsesUserIdAsKeyAndConfiguredTopic() throws Exception {
        when(kafka.send(eq("im-dm-events"), eq("7"), anyString()))
            .thenReturn(new CompletableFuture<SendResult<String, String>>());

        KafkaImMessagePublisher publisher =
            new KafkaImMessagePublisher(kafka, objectMapper, "im-dm-events");
        MessageVO message = new MessageVO(1L, 2L, 3L, "hi", null);

        publisher.publish(7L, new MessageEvent("new_message", 3L, message));

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("im-dm-events"), eq("7"), payload.capture());
        MessageEvent decoded = objectMapper.readValue(payload.getValue(), MessageEvent.class);
        assertEquals("new_message", decoded.type());
        assertEquals(3L, decoded.conversationId());
    }
}
