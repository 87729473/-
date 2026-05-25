package com.autoreview.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 权限DTO
 */
public class PermissionDTO {

    /**
     * 权限响应
     */
    @Data
    public static class PermissionResponse {
        private Long id;
        private String name;
        private String code;
        private String type;
        private Long parentId;
        private String path;
        private String icon;
        private Integer sort;
        private Integer status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<PermissionResponse> children;
    }

    /**
     * 创建权限请求
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "权限名称不能为空")
        private String name;

        @NotBlank(message = "权限编码不能为空")
        private String code;

        @NotBlank(message = "权限类型不能为空")
        private String type;

        private Long parentId = 0L;
        private String path;
        private String icon;
        private Integer sort = 0;
        private Integer status = 1;
    }

    /**
     * 更新权限请求
     */
    @Data
    public static class UpdateRequest {
        private String name;
        private String path;
        private String icon;
        private Integer sort;
        private Integer status;
    }

    /**
     * 权限树响应
     */
    @Data
    public static class TreeResponse {
        private Long id;
        private String label;
        private String code;
        private String type;
        private Long parentId;
        private List<TreeResponse> children;
    }
}
