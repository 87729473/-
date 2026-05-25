package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.RoleDTO;
import com.autoreview.service.RoleService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色管理控制器
 */
@RestController
@RequestMapping("/api/roles")
public class RoleController {

    @Autowired
    private RoleService roleService;

    /**
     * 获取角色列表
     */
    @GetMapping
    public Result<List<RoleDTO.RoleResponse>> getRoleList() {
        return Result.success(roleService.getRoleList());
    }

    /**
     * 获取角色详情
     */
    @GetMapping("/{id}")
    public Result<RoleDTO.RoleResponse> getRoleById(@PathVariable Long id) {
        return Result.success(roleService.getRoleById(id));
    }

    /**
     * 创建角色
     */
    @PostMapping
    public Result<Void> createRole(@Valid @RequestBody RoleDTO.CreateRequest request) {
        roleService.createRole(request);
        return Result.success();
    }

    /**
     * 更新角色
     */
    @PutMapping("/{id}")
    public Result<Void> updateRole(@PathVariable Long id, @RequestBody RoleDTO.UpdateRequest request) {
        roleService.updateRole(id, request);
        return Result.success();
    }

    /**
     * 删除角色
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteRole(@PathVariable Long id) {
        roleService.deleteRole(id);
        return Result.success();
    }

    /**
     * 分配权限
     */
    @PostMapping("/{id}/permissions")
    public Result<Void> assignPermissions(@PathVariable Long id, @Valid @RequestBody RoleDTO.AssignPermissionRequest request) {
        roleService.assignPermissions(id, request.getPermissionIds());
        return Result.success();
    }

    /**
     * 获取角色的权限ID列表
     */
    @GetMapping("/{id}/permissions")
    public Result<List<Long>> getRolePermissionIds(@PathVariable Long id) {
        return Result.success(roleService.getRolePermissionIds(id));
    }
}
