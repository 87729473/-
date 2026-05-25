package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.UserDTO;
import com.autoreview.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户管理控制器
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 获取用户列表（管理员）
     */
    @GetMapping
    public Result<List<UserDTO.UserResponse>> getUserList() {
        return Result.success(userService.getUserList());
    }

    /**
     * 获取用户详情（管理员）
     */
    @GetMapping("/{id}")
    public Result<UserDTO.UserResponse> getUserById(@PathVariable Long id) {
        return Result.success(userService.getUserById(id));
    }

    /**
     * 创建用户（管理员）
     */
    @PostMapping
    public Result<Void> createUser(@Valid @RequestBody UserDTO.CreateRequest request) {
        userService.createUser(request);
        return Result.success();
    }

    /**
     * 更新用户（管理员）
     */
    @PutMapping("/{id}")
    public Result<Void> updateUser(@PathVariable Long id, @RequestBody UserDTO.UpdateRequest request) {
        userService.updateUser(id, request);
        return Result.success();
    }

    /**
     * 删除用户（管理员）
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return Result.success();
    }

    /**
     * 修改密码（管理员）
     */
    @PutMapping("/{id}/password")
    public Result<Void> updatePassword(@PathVariable Long id, @Valid @RequestBody UserDTO.PasswordRequest request) {
        userService.updatePassword(id, request);
        return Result.success();
    }
}
