package com.autoreview.service;

import com.autoreview.dto.UserDTO;
import com.autoreview.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 用户服务接口
 */
public interface UserService extends IService<User> {

    /**
     * 用户登录
     */
    UserDTO.LoginResponse login(UserDTO.LoginRequest request);

    /**
     * 用户注册
     */
    void register(UserDTO.RegisterRequest request);

    /**
     * 创建用户（管理员）
     */
    void createUser(UserDTO.CreateRequest request);

    /**
     * 更新用户
     */
    void updateUser(Long id, UserDTO.UpdateRequest request);

    /**
     * 删除用户
     */
    void deleteUser(Long id);

    /**
     * 获取用户信息
     */
    UserDTO.UserResponse getUserById(Long id);

    /**
     * 获取用户列表
     */
    List<UserDTO.UserResponse> getUserList();

    /**
     * 获取当前登录用户
     */
    UserDTO.UserResponse getCurrentUser(String username);

    /**
     * 修改密码
     */
    void updatePassword(Long id, UserDTO.PasswordRequest request);
}
