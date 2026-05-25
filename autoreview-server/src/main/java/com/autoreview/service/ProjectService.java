package com.autoreview.service;

import com.autoreview.dto.ProjectDTO;
import com.autoreview.entity.Project;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 测评项目服务接口
 */
public interface ProjectService extends IService<Project> {

    /**
     * 创建项目
     */
    ProjectDTO.ProjectResponse createProject(ProjectDTO.CreateRequest request, Long creatorId);

    /**
     * 更新项目
     */
    ProjectDTO.ProjectResponse updateProject(Long id, ProjectDTO.UpdateRequest request);

    /**
     * 获取项目详情
     */
    ProjectDTO.ProjectResponse getProjectDetail(Long id);

    /**
     * 分页查询项目列表
     */
    ProjectDTO.PageResponse listProjects(ProjectDTO.ListRequest request, Long userId);

    /**
     * 删除项目
     */
    void deleteProject(Long id);

    /**
     * 生成测评脚本
     */
    void generateScript(Long projectId, String customPrompt, String modelType);

    /**
     * 开始视频剪辑
     */
    void startEditing(Long projectId, Boolean autoEdit);

    /**
     * 获取脚本生成进度
     */
    java.util.Map<String, Object> getGenerateProgress(Long projectId);

    /**
     * 获取状态名称
     */
    String getStatusName(Integer status);

    /**
     * 获取产品类型名称
     */
    String getProductTypeName(Integer type);

    /**
     * 获取测评类型名称
     */
    String getReviewTypeName(Integer type);
}
