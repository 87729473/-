package com.autoreview.service;

import com.autoreview.dto.PermissionDTO;
import com.autoreview.entity.Permission;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 权限服务接口
 */
public interface PermissionService extends IService<Permission> {

    /**
     * 获取权限列表
     */
    List<PermissionDTO.PermissionResponse> getPermissionList();

    /**
     * 获取权限树
     */
    List<PermissionDTO.TreeResponse> getPermissionTree();

    /**
     * 获取权限详情
     */
    PermissionDTO.PermissionResponse getPermissionById(Long id);

    /**
     * 创建权限
     */
    void createPermission(PermissionDTO.CreateRequest request);

    /**
     * 更新权限
     */
    void updatePermission(Long id, PermissionDTO.UpdateRequest request);

    /**
     * 删除权限
     */
    void deletePermission(Long id);

    /**
     * 根据用户ID获取权限列表
     */
    List<String> getUserPermissionCodes(Long userId);

    /**
     * 根据角色ID获取权限列表
     */
    List<Permission> getPermissionsByRoleId(Long roleId);
}
