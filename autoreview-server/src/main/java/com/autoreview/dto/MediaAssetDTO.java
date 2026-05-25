package com.autoreview.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 素材数据传输对象
 */
public class MediaAssetDTO {

    /**
     * 创建素材请求
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "文件名不能为空")
        private String fileName;

        @NotBlank(message = "文件路径不能为空")
        private String filePath;

        @NotBlank(message = "文件类型不能为空")
        private String type;

        private Long productId;
        private Long projectId;
        private Long fileSize;
        private String mimeType;
        private String thumbnail;
        private Float duration;
        private String resolution;
        private Integer width;
        private Integer height;
        private List<String> tags;
        private Map<String, Object> metadata;
    }

    /**
     * 更新素材请求
     */
    @Data
    public static class UpdateRequest {
        private List<String> tags;
        private Map<String, Object> metadata;
    }

    /**
     * 素材列表查询请求
     */
    @Data
    public static class ListRequest {
        private Long productId;
        private Long projectId;
        private String type;
        private String keyword;
        private String tag;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    /**
     * 素材响应数据
     */
    @Data
    public static class AssetResponse {
        private Long id;
        private Long productId;
        private Long projectId;
        private String type;
        private String typeName;
        private String fileName;
        private String filePath;
        private Long fileSize;
        private String fileSizeDisplay;
        private String mimeType;
        private String thumbnail;
        private Float duration;
        private String durationDisplay;
        private String resolution;
        private Integer width;
        private Integer height;
        private List<String> tags;
        private Map<String, Object> metadata;
        private Long userId;
        private String uploaderName;
        private String createdAt;
    }

    /**
     * 分页响应
     */
    @Data
    public static class PageResponse {
        private List<AssetResponse> list;
        private Long total;
        private Integer pageNum;
        private Integer pageSize;
    }

    /**
     * 文件上传响应
     */
    @Data
    public static class UploadResponse {
        private Long id;
        private String fileName;
        private String filePath;
        private String type;
        private Long fileSize;
        private String thumbnail;
    }
}
