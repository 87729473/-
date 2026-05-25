package com.autoreview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色DTO
 */
public class RoleDTO {

    /**
     * 角色响应
     */
    @Data
    public static class RoleResponse {
        private Long id;
        private String name;
        private String code;
        private String description;
        private Integer status;
        private Integer sort;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<Long> permissionIds;
    }

    /**
     * 创建角色请求
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "角色名称不能为空")
        private String name;

        @NotBlank(message = "角色编码不能为空")
        private String code;

        private String description;
        private Integer status = 1;
        private Integer sort = 0;
        private List<Long> permissionIds;
    }

    /**
     * 更新角色请求
     */
    @Data
    public static class UpdateRequest {
        private String name;
        private String description;
        private Integer status;
        private Integer sort;
        private List<Long> permissionIds;
    }

    /**
     * 分配权限请求
     */
    @Data
    public static class AssignPermissionRequest {
        @NotNull(message = "权限ID列表不能为空")
        private List<Long> permissionIds;
    }
}
