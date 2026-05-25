package com.autoreview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 测评项目数据传输对象
 */
public class ProjectDTO {

    /**
     * 创建项目请求
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "项目名称不能为空")
        private String name;

        @NotBlank(message = "产品名称不能为空")
        private String productName;

        @NotNull(message = "产品类型不能为空")
        private Integer productType;

        @NotNull(message = "测评类型不能为空")
        private Integer reviewType;

        private String description;

        /** 素材文件列表 */
        private List<String> materialFiles;

        /** 项目参数配置 */
        private ConfigParams configParams;
    }

    /**
     * 更新项目请求
     */
    @Data
    public static class UpdateRequest {
        private String name;
        private String productName;
        private Integer productType;
        private Integer reviewType;
        private String description;
        private List<String> materialFiles;
        private ConfigParams configParams;
        private String outputVideoPath;
        private Integer status;
    }

    /**
     * 项目参数配置
     */
    @Data
    public static class ConfigParams {
        /** 视频时长（秒） */
        private Integer duration;

        /** 视频分辨率：0-720p 1-1080p 2-2K 3-4K */
        private Integer resolution;

        /** 视频风格：0-科技感 1-简约 2-活泼 3-专业 */
        private Integer style;

        /** 背景音乐类型：0-电子 1-轻音乐 2-无 */
        private Integer bgmType;

        /** 是否自动配音 */
        private Boolean autoVoice;

        /** 配音类型：0-男声 1-女声 2-AI合成 */
        private Integer voiceType;

        /** 字幕样式：0-简约 1-科技 2-卡通 */
        private Integer subtitleStyle;
    }

    /**
     * 项目列表查询请求
     */
    @Data
    public static class ListRequest {
        private String keyword;
        private Integer status;
        private Integer productType;
        private Integer reviewType;
        private Integer pageNum = 1;
        private Integer pageSize = 10;
    }

    /**
     * 项目响应数据
     */
    @Data
    public static class ProjectResponse {
        private Long id;
        private String name;
        private String productName;
        private Integer productType;
        private String productTypeName;
        private Integer reviewType;
        private String reviewTypeName;
        private String description;
        private Integer status;
        private String statusName;
        private Long creatorId;
        private String creatorName;
        private List<String> materialFiles;
        /** 素材详细信息列表（从素材管理关联查询） */
        private List<Map<String, Object>> materialDetails;
        private Object scriptContent;
        private Object storyboardData;
        private String outputVideoPath;
        /** 输出视频完整访问URL */
        private String outputVideoUrl;
        private ConfigParams configParams;
        private String createdAt;
        private String updatedAt;
    }

    /**
     * 分页响应
     */
    @Data
    public static class PageResponse {
        private List<ProjectResponse> list;
        private Long total;
        private Integer pageNum;
        private Integer pageSize;
    }

    /**
     * 生成脚本请求
     */
    @Data
    public static class GenerateScriptRequest {
        @NotNull(message = "项目ID不能为空")
        private Long projectId;

        /** 自定义提示词 */
        private String customPrompt;

        /** 模型类型：cloud-云端模型，local-本地模型 */
        private String modelType;

        /** 是否启用搜索增强 */
        private Boolean enableSearch;
    }

    /**
     * 开始剪辑请求
     */
    @Data
    public static class StartEditRequest {
        @NotNull(message = "项目ID不能为空")
        private Long projectId;

        /** 是否使用AI自动剪辑 */
        private Boolean autoEdit;
    }
}
