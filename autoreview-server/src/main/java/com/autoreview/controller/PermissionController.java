package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.PermissionDTO;
import com.autoreview.service.PermissionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 权限管理控制器
 */
@RestController
@RequestMapping("/api/permissions")
public class PermissionController {

    @Autowired
    private PermissionService permissionService;

    /**
     * 获取权限列表
     */
    @GetMapping
    public Result<List<PermissionDTO.PermissionResponse>> getPermissionList() {
        return Result.success(permissionService.getPermissionList());
    }

    /**
     * 获取权限树
     */
    @GetMapping("/tree")
    public Result<List<PermissionDTO.TreeResponse>> getPermissionTree() {
        return Result.success(permissionService.getPermissionTree());
    }

    /**
     * 获取权限详情
     */
    @GetMapping("/{id}")
    public Result<PermissionDTO.PermissionResponse> getPermissionById(@PathVariable Long id) {
        return Result.success(permissionService.getPermissionById(id));
    }

    /**
     * 创建权限
     */
    @PostMapping
    public Result<Void> createPermission(@Valid @RequestBody PermissionDTO.CreateRequest request) {
        permissionService.createPermission(request);
        return Result.success();
    }

    /**
     * 更新权限
     */
    @PutMapping("/{id}")
    public Result<Void> updatePermission(@PathVariable Long id, @RequestBody PermissionDTO.UpdateRequest request) {
        permissionService.updatePermission(id, request);
        return Result.success();
    }

    /**
     * 删除权限
     */
    @DeleteMapping("/{id}")
    public Result<Void> deletePermission(@PathVariable Long id) {
        permissionService.deletePermission(id);
        return Result.success();
    }
}
