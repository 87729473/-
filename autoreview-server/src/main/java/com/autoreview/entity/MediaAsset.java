package com.autoreview.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 素材实体类
 */
@Data
@TableName("media_asset")
public class MediaAsset {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联产品ID */
    private Long productId;

    /** 关联项目ID */
    private Long projectId;

    /** 类型: video/image/audio/document */
    private String type;

    /** 原始文件名 */
    private String fileName;

    /** 文件存储路径 */
    private String filePath;

    /** 文件大小(字节) */
    private Long fileSize;

    /** MIME类型 */
    private String mimeType;

    /** 缩略图路径 */
    private String thumbnail;

    /** 视频时长(秒) */
    private Float duration;

    /** 分辨率 如 1920x1080 */
    private String resolution;

    /** 宽度(像素) */
    private Integer width;

    /** 高度(像素) */
    private Integer height;

    /** 标签数组(JSON) */
    private String tags;

    /** 额外元数据(JSON) */
    private String metadata;

    /** 上传者ID */
    private Long userId;

    /** 上传时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}
