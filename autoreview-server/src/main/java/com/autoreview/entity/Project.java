package com.autoreview.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 测评项目实体类
 */
@Data
@TableName("review_project")
public class Project {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 项目名称 */
    private String name;

    /** 产品名称 */
    private String productName;

    /** 产品类型：0-软件 1-硬件 2-服务 */
    private Integer productType;

    /** 测评类型：0-开箱 1-性能测试 2-对比评测 3-深度体验 */
    private Integer reviewType;

    /** 项目描述 */
    private String description;

    /** 状态：0-草稿 1-生成脚本中 2-脚本待审核 3-剪辑中 4-渲染中 5-已完成 6-失败 */
    private Integer status;

    /** 创建者ID */
    private Long creatorId;

    /** 素材文件路径（JSON数组） */
    private String materialFiles;

    /** 生成的脚本内容（JSON） */
    private String scriptContent;

    /** 分镜数据（JSON） */
    private String storyboardData;

    /** 输出视频路径 */
    private String outputVideoPath;

    /** 项目参数配置（JSON） */
    private String configParams;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}
