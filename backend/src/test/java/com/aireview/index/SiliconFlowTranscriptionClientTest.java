package com.aireview.index;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SiliconFlowTranscriptionClientTest {

    @Test
    void stripsSenseVoiceRichTextTags() {
        String raw = "<|zh|><|NEUTRAL|><|Speech|>帮我查一下差旅报销标准 <|woitn|>";

        assertThat(SiliconFlowTranscriptionClient.stripRichTextTags(raw))
            .isEqualTo("帮我查一下差旅报销标准");
    }

    @Test
    void keepsOrdinaryTextUnchanged() {
        assertThat(SiliconFlowTranscriptionClient.stripRichTextTags("  今天天气怎么样？  "))
            .isEqualTo("今天天气怎么样？");
        assertThat(SiliconFlowTranscriptionClient.stripRichTextTags(null)).isEmpty();
    }
}
