package com.autoreview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI模型配置历史记录实体
 */
@Data
@TableName("llm_config_history")
public class LlmConfigHistory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String model;

    private String baseUrl;

    private String apiKey;

    private Integer maxTokens;

    private Double temperature;

    private Integer isDefault;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
