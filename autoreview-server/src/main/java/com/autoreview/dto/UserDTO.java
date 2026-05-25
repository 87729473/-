package com.autoreview.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户数据传输对象
 */
public class UserDTO {

    /**
     * 用户登录请求
     */
    @Data
    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;
    }

    /**
     * 用户注册请求
     */
    @Data
    public static class RegisterRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 20, message = "用户名长度3-20位")
        private String username;

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, message = "密码至少6位")
        private String password;

        private String nickname;

        @Email(message = "邮箱格式不正确")
        private String email;
    }

    /**
     * 创建用户请求（管理员）
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;

        private String nickname;
        private String email;

        @NotNull(message = "角色不能为空")
        private Integer role;
    }

    /**
     * 更新用户请求
     */
    @Data
    public static class UpdateRequest {
        private String nickname;
        private String email;
        private Integer role;
        private Integer status;
    }

    /**
     * 用户响应数据
     */
    @Data
    public static class UserResponse {
        private Long id;
        private String username;
        private String password;
        private String nickname;
        private String email;
        private Integer role;
        private String roleName;
        private Integer status;
        private String statusName;
        private String createdAt;
    }

    /**
     * 登录响应
     */
    @Data
    public static class LoginResponse {
        private String token;
        private UserResponse user;
    }

    /**
     * 修改密码请求
     */
    @Data
    public static class PasswordRequest {
        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, message = "密码至少6位")
        private String newPassword;
    }
}
