package com.autoreview.service.impl;

import com.autoreview.dto.RoleDTO;
import com.autoreview.entity.Role;
import com.autoreview.entity.RolePermission;
import com.autoreview.mapper.RoleMapper;
import com.autoreview.mapper.RolePermissionMapper;
import com.autoreview.service.RoleService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色服务实现
 */
@Service
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {

    @Autowired
    private RolePermissionMapper rolePermissionMapper;

    @Override
    public List<RoleDTO.RoleResponse> getRoleList() {
        List<Role> roles = list(new LambdaQueryWrapper<Role>()
                .eq(Role::getDeleted, 0)
                .orderByAsc(Role::getSort));

        return roles.stream().map(role -> {
            RoleDTO.RoleResponse response = new RoleDTO.RoleResponse();
            BeanUtils.copyProperties(role, response);
            response.setPermissionIds(getRolePermissionIds(role.getId()));
            return response;
        }).toList();
    }

    @Override
    public RoleDTO.RoleResponse getRoleById(Long id) {
        Role role = getById(id);
        if (role == null || role.getDeleted() == 1) {
            throw new RuntimeException("角色不存在");
        }

        RoleDTO.RoleResponse response = new RoleDTO.RoleResponse();
        BeanUtils.copyProperties(role, response);
        response.setPermissionIds(getRolePermissionIds(id));
        return response;
    }

    @Override
    @Transactional
    public void createRole(RoleDTO.CreateRequest request) {
        // 检查编码是否重复
        long count = count(new LambdaQueryWrapper<Role>()
                .eq(Role::getCode, request.getCode())
                .eq(Role::getDeleted, 0));
        if (count > 0) {
            throw new RuntimeException("角色编码已存在");
        }

        Role role = new Role();
        BeanUtils.copyProperties(request, role);
        save(role);

        // 分配权限
        if (request.getPermissionIds() != null && !request.getPermissionIds().isEmpty()) {
            assignPermissions(role.getId(), request.getPermissionIds());
        }
    }

    @Override
    @Transactional
    public void updateRole(Long id, RoleDTO.UpdateRequest request) {
        Role role = getById(id);
        if (role == null || role.getDeleted() == 1) {
            throw new RuntimeException("角色不存在");
        }

        if (request.getName() != null) {
            role.setName(request.getName());
        }
        if (request.getDescription() != null) {
            role.setDescription(request.getDescription());
        }
        if (request.getStatus() != null) {
            role.setStatus(request.getStatus());
        }
        if (request.getSort() != null) {
            role.setSort(request.getSort());
        }
        updateById(role);

        // 更新权限
        if (request.getPermissionIds() != null) {
            assignPermissions(id, request.getPermissionIds());
        }
    }

    @Override
    @Transactional
    public void deleteRole(Long id) {
        Role role = getById(id);
        if (role == null || role.getDeleted() == 1) {
            throw new RuntimeException("角色不存在");
        }

        // 软删除角色
        role.setDeleted(1);
        updateById(role);

        // 删除角色权限关联
        rolePermissionMapper.deleteByRoleId(id);
    }

    @Override
    @Transactional
    public void assignPermissions(Long id, List<Long> permissionIds) {
        // 先删除原有权限
        rolePermissionMapper.deleteByRoleId(id);

        // 添加新权限
        if (permissionIds != null && !permissionIds.isEmpty()) {
            for (Long permissionId : permissionIds) {
                RolePermission rp = new RolePermission();
                rp.setRoleId(id);
                rp.setPermissionId(permissionId);
                rolePermissionMapper.insert(rp);
            }
        }
    }

    @Override
    public List<Long> getRolePermissionIds(Long id) {
        return rolePermissionMapper.selectPermissionIdsByRoleId(id);
    }
}
