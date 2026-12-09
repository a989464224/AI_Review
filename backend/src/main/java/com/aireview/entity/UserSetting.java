package com.aireview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 用户设置，对齐 memos 的 store.UserSetting（key-value，value 为 JSON）。
 *
 * <p>{@code key} / {@code value} 是 MySQL 关键字，MyBatis-Plus 自动生成的 SQL 必须加反引号，
 * 否则报 {@code You have an error in your SQL syntax ... near 'key,value'}（设置页会 500）。
 */
@Data
@TableName("user_setting")
public class UserSetting {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** GENERAL / TAGS / EDITOR / WEBHOOKS。 */
    @TableField("`key`")
    private String key;

    /** JSON 字符串。 */
    @TableField("`value`")
    private String value;
}
