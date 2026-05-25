package com.autoreview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 产品数据传输对象
 */
public class ProductDTO {

    /**
     * 创建产品请求
     */
    @Data
    public static class CreateRequest {
        @NotBlank(message = "产品名称不能为空")
        private String name;

        private String brand;

        private String model;

        private String category;

        private BigDecimal price;

        /** 产品参数规格 */
        private Map<String, Object> specs;

        private String description;

        private String coverImage;
    }

    /**
     * 更新产品请求
     */
    @Data
    public static class UpdateRequest {
        private String name;
        private String brand;
        private String model;
        private String category;
        private BigDecimal price;
        private Map<String, Object> specs;
        private String description;
        private String coverImage;
    }

    /**
     * 产品列表查询请求
     */
    @Data
    public static class ListRequest {
        private String keyword;
        private String category;
        private String brand;
        private Integer pageNum = 1;
        private Integer pageSize = 10;
    }

    /**
     * 产品响应数据
     */
    @Data
    public static class ProductResponse {
        private Long id;
        private String name;
        private String brand;
        private String model;
        private String category;
        private BigDecimal price;
        private Map<String, Object> specs;
        private String description;
        private String coverImage;
        private Long userId;
        private String creatorName;
        private String createdAt;
        private String updatedAt;
    }

    /**
     * 分页响应
     */
    @Data
    public static class PageResponse {
        private java.util.List<ProductResponse> list;
        private Long total;
        private Integer pageNum;
        private Integer pageSize;
    }
}
