package com.aireview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** 问答消息：role 为 user / assistant，citations 为引用快照 JSON 字符串。 */
@Data
@TableName("chat_message")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sessionId;
    /** user / assistant */
    private String role;
    private String content;
    /** 引用快照（JSON 字符串），仅 assistant 可能有。 */
    private String citations;
    private LocalDateTime createdAt;
}
