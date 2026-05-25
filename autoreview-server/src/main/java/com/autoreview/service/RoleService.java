package com.autoreview.service;

import com.autoreview.dto.RoleDTO;
import com.autoreview.entity.Role;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 角色服务接口
 */
public interface RoleService extends IService<Role> {

    /**
     * 获取角色列表
     */
    List<RoleDTO.RoleResponse> getRoleList();

    /**
     * 获取角色详情
     */
    RoleDTO.RoleResponse getRoleById(Long id);

    /**
     * 创建角色
     */
    void createRole(RoleDTO.CreateRequest request);

    /**
     * 更新角色
     */
    void updateRole(Long id, RoleDTO.UpdateRequest request);

    /**
     * 删除角色
     */
    void deleteRole(Long id);

    /**
     * 分配权限
     */
    void assignPermissions(Long id, List<Long> permissionIds);

    /**
     * 获取角色的权限ID列表
     */
    List<Long> getRolePermissionIds(Long id);
}
