package com.autoreview.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品实体类
 */
@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 产品名称 */
    private String name;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 品类: 手机/电脑/耳机/平板等 */
    private String category;

    /** 价格 */
    private BigDecimal price;

    /** 产品参数规格(JSON格式) */
    private String specs;

    /** 产品描述 */
    private String description;

    /** 产品封面图 */
    private String coverImage;

    /** 创建者ID */
    private Long userId;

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
