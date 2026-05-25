package com.autoreview.service;

import com.autoreview.dto.ProductDTO;
import com.autoreview.entity.Product;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 产品服务接口
 */
public interface ProductService extends IService<Product> {

    /**
     * 创建产品
     */
    ProductDTO.ProductResponse createProduct(ProductDTO.CreateRequest request, Long userId);

    /**
     * 更新产品
     */
    ProductDTO.ProductResponse updateProduct(Long id, ProductDTO.UpdateRequest request);

    /**
     * 获取产品详情
     */
    ProductDTO.ProductResponse getProductDetail(Long id);

    /**
     * 分页查询产品列表
     */
    ProductDTO.PageResponse listProducts(ProductDTO.ListRequest request);

    /**
     * 删除产品
     */
    void deleteProduct(Long id);

    /**
     * 获取所有品类列表
     */
    java.util.List<String> getCategories();

    /**
     * 获取所有品牌列表
     */
    java.util.List<String> getBrands();
}
