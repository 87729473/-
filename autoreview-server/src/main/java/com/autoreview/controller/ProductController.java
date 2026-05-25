package com.autoreview.controller;

import com.autoreview.common.Result;
import com.autoreview.dto.ProductDTO;
import com.autoreview.entity.User;
import com.autoreview.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 产品管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * 创建产品
     */
    @PostMapping
    public Result<ProductDTO.ProductResponse> createProduct(
            @Valid @RequestBody ProductDTO.CreateRequest request,
            @AuthenticationPrincipal User user) {
        // 开发模式：如果用户未登录，使用默认用户ID
        Long userId = user != null ? user.getId() : 1L;
        log.info("创建产品: userId={}, name={}", userId, request.getName());
        ProductDTO.ProductResponse response = productService.createProduct(request, userId);
        return Result.success(response);
    }

    /**
     * 更新产品
     */
    @PutMapping("/{id}")
    public Result<ProductDTO.ProductResponse> updateProduct(
            @PathVariable Long id,
            @RequestBody ProductDTO.UpdateRequest request) {
        log.info("更新产品: id={}", id);
        ProductDTO.ProductResponse response = productService.updateProduct(id, request);
        return Result.success(response);
    }

    /**
     * 获取产品详情
     */
    @GetMapping("/{id}")
    public Result<ProductDTO.ProductResponse> getProductDetail(@PathVariable Long id) {
        log.info("获取产品详情: id={}", id);
        ProductDTO.ProductResponse response = productService.getProductDetail(id);
        return Result.success(response);
    }

    /**
     * 分页查询产品列表
     */
    @GetMapping("/list")
    public Result<ProductDTO.PageResponse> listProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {

        ProductDTO.ListRequest request = new ProductDTO.ListRequest();
        request.setKeyword(keyword);
        request.setCategory(category);
        request.setBrand(brand);
        request.setPageNum(pageNum);
        request.setPageSize(pageSize);

        ProductDTO.PageResponse response = productService.listProducts(request);
        return Result.success(response);
    }

    /**
     * 删除产品
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteProduct(@PathVariable Long id) {
        log.info("删除产品: id={}", id);
        productService.deleteProduct(id);
        return Result.success();
    }

    /**
     * 获取所有品类选项
     */
    @GetMapping("/categories")
    public Result<List<String>> getCategories() {
        List<String> categories = productService.getCategories();
        return Result.success(categories);
    }

    /**
     * 获取所有品牌选项
     */
    @GetMapping("/brands")
    public Result<List<String>> getBrands() {
        List<String> brands = productService.getBrands();
        return Result.success(brands);
    }

    /**
     * 获取预设品类列表
     */
    @GetMapping("/category-options")
    public Result<List<java.util.Map<String, Object>>> getCategoryOptions() {
        List<String> categories = Arrays.asList(
                "手机", "电脑", "平板", "耳机", "音箱",
                "相机", "智能手表", "智能家居", "游戏设备", "其他"
        );

        List<java.util.Map<String, Object>> options = new java.util.ArrayList<>();
        for (String category : categories) {
            java.util.Map<String, Object> option = new java.util.HashMap<>();
            option.put("value", category);
            option.put("label", category);
            options.add(option);
        }
        return Result.success(options);
    }
}
