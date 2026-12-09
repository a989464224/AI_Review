package com.aireview.controller;

import com.aireview.common.BusinessException;
import com.aireview.common.Result;
import com.aireview.common.ResultCode;
import com.aireview.dto.TextModel;
import com.aireview.index.IndexingException;
import com.aireview.index.ModelClientProvider;
import com.aireview.service.InstanceSettingService;
import com.aireview.util.UserContext;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 问答辅助接口：可选文本模型列表（脱敏）与提示词增强。所有登录用户可用。
 */
@RestController
@RequestMapping("/api/chat")
public class ChatAssistController {

    private final InstanceSettingService instanceSettingService;
    private final ModelClientProvider modelClientProvider;

    public ChatAssistController(InstanceSettingService instanceSettingService,
        ModelClientProvider modelClientProvider) {
        this.instanceSettingService = instanceSettingService;
        this.modelClientProvider = modelClientProvider;
    }

    /** 问答页可选文本模型列表；刻意不返回 apiKey、baseUrl 等敏感配置。 */
    @GetMapping("/models")
    public Result<List<TextModel.Option>> models() {
        UserContext.require();
        return Result.ok(instanceSettingService.getTextModels().stream()
            .filter(TextModel::enabled)
            .map(TextModel::toOption)
            .toList());
    }

    /** 增强提示词：按选定模型把用户输入改写为更清晰具体的提示词。 */
    @PostMapping("/enhance-prompt")
    public Result<EnhancePromptVO> enhancePrompt(@RequestBody EnhancePromptRequest request) {
        UserContext.require();
        String question = request.question() == null ? "" : request.question().trim();
        if (question.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "问题不能为空");
        }
        try {
            return Result.ok(new EnhancePromptVO(
                modelClientProvider.enhancePrompt(question, request.modelId())));
        } catch (IndexingException exception) {
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE,
                "AI 服务暂时不可用，请稍后重试");
        }
    }

    /** 语音转文字：接收浏览器录音，返回可直接填入输入框的文字。 */
    @PostMapping("/transcribe")
    public Result<TranscriptionVO> transcribe(@RequestParam("file") MultipartFile file) {
        UserContext.require();
        if (file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音文件为空");
        }
        if (file.getSize() > MAX_AUDIO_BYTES) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音文件不能超过 10MB");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            filename = "audio.webm";
        }
        try {
            return Result.ok(new TranscriptionVO(
                modelClientProvider.transcribe(file.getBytes(), filename, file.getContentType())));
        } catch (IndexingException exception) {
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE, "语音识别服务暂时不可用，请稍后重试");
        } catch (IOException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音文件读取失败");
        }
    }

    private static final long MAX_AUDIO_BYTES = 10L * 1024 * 1024;

    public record EnhancePromptRequest(@NotBlank String question, String modelId) {}

    public record EnhancePromptVO(String enhanced) {}

    public record TranscriptionVO(String text) {}
}
