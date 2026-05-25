package com.autoreview.service.impl;

import com.autoreview.dto.PermissionDTO;
import com.autoreview.entity.Permission;
import com.autoreview.entity.RolePermission;
import com.autoreview.entity.UserRole;
import com.autoreview.mapper.PermissionMapper;
import com.autoreview.mapper.RolePermissionMapper;
import com.autoreview.mapper.UserRoleMapper;
import com.autoreview.service.PermissionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 权限服务实现
 */
@Service
public class PermissionServiceImpl extends ServiceImpl<PermissionMapper, Permission> implements PermissionService {

    @Autowired
    private RolePermissionMapper rolePermissionMapper;

    @Autowired
    private UserRoleMapper userRoleMapper;

    @Override
    public List<PermissionDTO.PermissionResponse> getPermissionList() {
        List<Permission> permissions = list(new LambdaQueryWrapper<Permission>()
                .eq(Permission::getDeleted, 0)
                .orderByAsc(Permission::getSort));

        return permissions.stream().map(permission -> {
            PermissionDTO.PermissionResponse response = new PermissionDTO.PermissionResponse();
            BeanUtils.copyProperties(permission, response);
            return response;
        }).toList();
    }

    @Override
    public List<PermissionDTO.TreeResponse> getPermissionTree() {
        List<Permission> permissions = list(new LambdaQueryWrapper<Permission>()
                .eq(Permission::getDeleted, 0)
                .eq(Permission::getStatus, 1)
                .orderByAsc(Permission::getSort));

        // 构建树形结构
        Map<Long, List<Permission>> parentMap = permissions.stream()
                .collect(Collectors.groupingBy(Permission::getParentId));

        return buildTree(parentMap, 0L);
    }

    private List<PermissionDTO.TreeResponse> buildTree(Map<Long, List<Permission>> parentMap, Long parentId) {
        List<PermissionDTO.TreeResponse> tree = new ArrayList<>();
        List<Permission> children = parentMap.get(parentId);

        if (children != null) {
            for (Permission permission : children) {
                PermissionDTO.TreeResponse node = new PermissionDTO.TreeResponse();
                node.setId(permission.getId());
                node.setLabel(permission.getName());
                node.setCode(permission.getCode());
                node.setType(permission.getType());
                node.setParentId(permission.getParentId());
                node.setChildren(buildTree(parentMap, permission.getId()));
                tree.add(node);
            }
        }

        return tree.isEmpty() ? null : tree;
    }

    @Override
    public PermissionDTO.PermissionResponse getPermissionById(Long id) {
        Permission permission = getById(id);
        if (permission == null || permission.getDeleted() == 1) {
            throw new RuntimeException("权限不存在");
        }

        PermissionDTO.PermissionResponse response = new PermissionDTO.PermissionResponse();
        BeanUtils.copyProperties(permission, response);
        return response;
    }

    @Override
    public void createPermission(PermissionDTO.CreateRequest request) {
        // 检查编码是否重复
        long count = count(new LambdaQueryWrapper<Permission>()
                .eq(Permission::getCode, request.getCode())
                .eq(Permission::getDeleted, 0));
        if (count > 0) {
            throw new RuntimeException("权限编码已存在");
        }

        Permission permission = new Permission();
        BeanUtils.copyProperties(request, permission);
        save(permission);
    }

    @Override
    public void updatePermission(Long id, PermissionDTO.UpdateRequest request) {
        Permission permission = getById(id);
        if (permission == null || permission.getDeleted() == 1) {
            throw new RuntimeException("权限不存在");
        }

        if (request.getName() != null) {
            permission.setName(request.getName());
        }
        if (request.getPath() != null) {
            permission.setPath(request.getPath());
        }
        if (request.getIcon() != null) {
            permission.setIcon(request.getIcon());
        }
        if (request.getSort() != null) {
            permission.setSort(request.getSort());
        }
        if (request.getStatus() != null) {
            permission.setStatus(request.getStatus());
        }
        updateById(permission);
    }

    @Override
    public void deletePermission(Long id) {
        Permission permission = getById(id);
        if (permission == null || permission.getDeleted() == 1) {
            throw new RuntimeException("权限不存在");
        }

        // 软删除权限
        permission.setDeleted(1);
        updateById(permission);
    }

    @Override
    public List<String> getUserPermissionCodes(Long userId) {
        // 获取用户角色ID列表
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(userId);
        if (roleIds.isEmpty()) {
            return List.of();
        }

        // 获取所有角色的权限ID
        List<Long> permissionIds = new ArrayList<>();
        for (Long roleId : roleIds) {
            permissionIds.addAll(rolePermissionMapper.selectPermissionIdsByRoleId(roleId));
        }

        if (permissionIds.isEmpty()) {
            return List.of();
        }

        // 查询权限编码
        List<Permission> permissions = listByIds(permissionIds);
        return permissions.stream()
                .filter(p -> p.getStatus() == 1)
                .map(Permission::getCode)
                .toList();
    }

    @Override
    public List<Permission> getPermissionsByRoleId(Long roleId) {
        List<Long> permissionIds = rolePermissionMapper.selectPermissionIdsByRoleId(roleId);
        if (permissionIds.isEmpty()) {
            return List.of();
        }
        return listByIds(permissionIds);
    }
}
