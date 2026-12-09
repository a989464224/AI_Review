package com.aireview.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 语音转文字客户端，遵循 OpenAI 兼容 transcriptions 协议：
 * {@code POST {baseUrl}/audio/transcriptions}，multipart 字段 {@code file} 与 {@code model}，
 * 响应 {@code {"text": "..."}}。
 *
 * <p>默认使用硅基流动免费模型 FunAudioLLM/SenseVoiceSmall（中文、方言识别效果好），
 * 地址与密钥复用嵌入模型配置中的 SiliconFlow 账号，无需额外申请。
 */
public class SiliconFlowTranscriptionClient {

    private static final String TRANSCRIBE_PATH = "/audio/transcriptions";
    private static final String DEFAULT_MODEL = "FunAudioLLM/SenseVoiceSmall";
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 60_000;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final String boundary;
    private final ObjectMapper objectMapper;

    public SiliconFlowTranscriptionClient(String baseUrl, String apiKey, ObjectMapper objectMapper) {
        this(baseUrl, apiKey, DEFAULT_MODEL, objectMapper);
    }

    public SiliconFlowTranscriptionClient(String baseUrl, String apiKey, String model,
        ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        requestFactory.setReadTimeout(READ_TIMEOUT_MS);
        requestFactory.setBufferRequestBody(true);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
        this.apiKey = apiKey;
        this.model = model;
        this.boundary = "aireview-asr-" + UUID.randomUUID().toString().replace("-", "");
        this.objectMapper = objectMapper;
    }

    /** 上传一段录音，返回识别出的文字。 */
    public String transcribe(byte[] audio, String filename) {
        return transcribe(audio, filename, null);
    }

    /**
     * 上传一段录音，返回识别出的文字。
     * contentType 必须是音频 MIME（浏览器录音为 audio/webm 或 audio/mp4）。
     */
    public String transcribe(byte[] audio, String filename, String contentType) {
        MediaType audioType = audioMediaType(contentType, filename);
        byte[] multipart = multipartBody(audio, filename, audioType);

        String raw;
        try {
            raw = restClient.post()
                .uri(TRANSCRIBE_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.parseMediaType("multipart/form-data; boundary=" + boundary))
                .body(multipart)
                .retrieve()
                .body(String.class);
        } catch (Exception exception) {
            throw new IndexingException("语音转写调用失败: " + exception.getMessage(), exception);
        }

        try {
            JsonNode response = objectMapper.readTree(raw);
            JsonNode text = response == null ? null : response.path("text");
            if (text == null || !text.isTextual()) {
                throw new IndexingException("语音转写响应缺少 text 字段");
            }
            return stripRichTextTags(text.asText());
        } catch (IOException exception) {
            throw new IndexingException("语音转写响应解析失败", exception);
        }
    }

    /**
     * 自己拼 multipart 字节体，而不是交给 FormHttpMessageConverter。
     * 后者会用 Transfer-Encoding: chunked 发送，SiliconFlow 不接受分块传输（直接 500 且无错误体）。
     * 传 byte[] 时 RestClient 会设置 Content-Length，上游才能正确解析。
     */
    private byte[] multipartBody(byte[] audio, String filename, MediaType audioType) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "--" + boundary + "\r\n");
        writeAscii(out, "Content-Disposition: form-data; name=\"file\"; filename=\""
            + safeFilename(filename) + "\"\r\n");
        writeAscii(out, "Content-Type: " + audioType + "\r\n\r\n");
        out.write(audio, 0, audio.length);
        writeAscii(out, "\r\n--" + boundary + "\r\n");
        writeAscii(out, "Content-Disposition: form-data; name=\"model\"\r\n\r\n");
        writeAscii(out, model + "\r\n");
        writeAscii(out, "--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.write(bytes, 0, bytes.length);
    }

    /** 文件名只用于 Content-Disposition，去掉引号与换行，避免头注入。 */
    private static String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "audio.webm";
        }
        return filename.replace("\"", "").replace("\r", "").replace("\n", "");
    }

    /** 优先使用上传方声明的音频类型，否则按扩展名兜底，绝不退回 octet-stream。 */
    private static MediaType audioMediaType(String contentType, String filename) {
        if (contentType != null && !contentType.isBlank()) {
            try {
                MediaType parsed = MediaType.parseMediaType(contentType);
                if (parsed.getType().equalsIgnoreCase("audio")) {
                    // 丢掉 codecs=opus 等参数：multipart 的 Content-Type 只保留 type/subtype 最稳
                    return new MediaType(parsed.getType(), parsed.getSubtype());
                }
            } catch (Exception ignored) {
                // 非法声明按扩展名兜底
            }
        }
        String name = filename == null ? "" : filename.toLowerCase();
        if (name.endsWith(".wav")) {
            return MediaType.parseMediaType("audio/wav");
        }
        if (name.endsWith(".mp3")) {
            return MediaType.parseMediaType("audio/mpeg");
        }
        if (name.endsWith(".m4a") || name.endsWith(".mp4")) {
            return MediaType.parseMediaType("audio/mp4");
        }
        return MediaType.parseMediaType("audio/webm");
    }

    /**
     * 去掉 SenseVoice 输出中的富文本标记（如 {@code <|zh|><|NEUTRAL|><|Speech|>}），
     * 只保留用户真正说出的文字，避免污染后续问答提示词。
     */
    static String stripRichTextTags(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("<\\|[^|]*\\|>", "").trim();
    }
}
