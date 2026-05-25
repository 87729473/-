package com.autoreview.service.impl;

import com.alibaba.fastjson2.JSON;
import com.autoreview.dto.ProductDTO;
import com.autoreview.entity.Product;
import com.autoreview.entity.User;
import com.autoreview.mapper.ProductMapper;
import com.autoreview.mapper.UserMapper;
import com.autoreview.service.ProductService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 产品服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {

    private final ProductMapper productMapper;
    private final UserMapper userMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional
    public ProductDTO.ProductResponse createProduct(ProductDTO.CreateRequest request, Long userId) {
        Product product = new Product();
        product.setName(request.getName());
        product.setBrand(request.getBrand());
        product.setModel(request.getModel());
        product.setCategory(request.getCategory());
        product.setPrice(request.getPrice());
        product.setDescription(request.getDescription());
        product.setCoverImage(request.getCoverImage());
        product.setUserId(userId);

        if (request.getSpecs() != null) {
            product.setSpecs(JSON.toJSONString(request.getSpecs()));
        }

        productMapper.insert(product);
        log.info("创建产品成功: id={}, name={}", product.getId(), product.getName());

        return convertToResponse(product);
    }

    @Override
    @Transactional
    public ProductDTO.ProductResponse updateProduct(Long id, ProductDTO.UpdateRequest request) {
        Product product = getById(id);
        if (product == null) {
            throw new RuntimeException("产品不存在");
        }

        if (StringUtils.hasText(request.getName())) {
            product.setName(request.getName());
        }
        if (request.getBrand() != null) {
            product.setBrand(request.getBrand());
        }
        if (request.getModel() != null) {
            product.setModel(request.getModel());
        }
        if (request.getCategory() != null) {
            product.setCategory(request.getCategory());
        }
        if (request.getPrice() != null) {
            product.setPrice(request.getPrice());
        }
        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
        }
        if (request.getCoverImage() != null) {
            product.setCoverImage(request.getCoverImage());
        }
        if (request.getSpecs() != null) {
            product.setSpecs(JSON.toJSONString(request.getSpecs()));
        }

        productMapper.updateById(product);
        log.info("更新产品成功: id={}", id);

        return convertToResponse(product);
    }

    @Override
    public ProductDTO.ProductResponse getProductDetail(Long id) {
        Product product = getById(id);
        if (product == null) {
            throw new RuntimeException("产品不存在");
        }
        return convertToResponse(product);
    }

    @Override
    public ProductDTO.PageResponse listProducts(ProductDTO.ListRequest request) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();

        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like(Product::getName, request.getKeyword())
                    .or()
                    .like(Product::getBrand, request.getKeyword())
                    .or()
                    .like(Product::getModel, request.getKeyword()));
        }
        if (StringUtils.hasText(request.getCategory())) {
            wrapper.eq(Product::getCategory, request.getCategory());
        }
        if (StringUtils.hasText(request.getBrand())) {
            wrapper.eq(Product::getBrand, request.getBrand());
        }

        wrapper.orderByDesc(Product::getCreatedAt);

        Page<Product> page = new Page<>(request.getPageNum(), request.getPageSize());
        Page<Product> result = productMapper.selectPage(page, wrapper);

        ProductDTO.PageResponse response = new ProductDTO.PageResponse();
        response.setList(result.getRecords().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList()));
        response.setTotal(result.getTotal());
        response.setPageNum((int) result.getCurrent());
        response.setPageSize((int) result.getSize());

        return response;
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        Product product = getById(id);
        if (product == null) {
            throw new RuntimeException("产品不存在");
        }
        productMapper.deleteById(id);
        log.info("删除产品成功: id={}", id);
    }

    @Override
    public List<String> getCategories() {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Product::getCategory)
                .groupBy(Product::getCategory)
                .isNotNull(Product::getCategory);
        return productMapper.selectObjs(wrapper).stream()
                .map(Object::toString)
                .collect(Collectors.toList());
    }

    @Override
    public List<String> getBrands() {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Product::getBrand)
                .groupBy(Product::getBrand)
                .isNotNull(Product::getBrand);
        return productMapper.selectObjs(wrapper).stream()
                .map(Object::toString)
                .collect(Collectors.toList());
    }

    private ProductDTO.ProductResponse convertToResponse(Product product) {
        ProductDTO.ProductResponse response = new ProductDTO.ProductResponse();
        response.setId(product.getId());
        response.setName(product.getName());
        response.setBrand(product.getBrand());
        response.setModel(product.getModel());
        response.setCategory(product.getCategory());
        response.setPrice(product.getPrice());
        response.setDescription(product.getDescription());
        response.setCoverImage(product.getCoverImage());
        response.setUserId(product.getUserId());

        // 获取创建者名称
        User creator = userMapper.selectById(product.getUserId());
        if (creator != null) {
            response.setCreatorName(creator.getNickname() != null ? creator.getNickname() : creator.getUsername());
        }

        // 解析JSON字段
        if (StringUtils.hasText(product.getSpecs())) {
            response.setSpecs(JSON.parseObject(product.getSpecs()));
        }

        if (product.getCreatedAt() != null) {
            response.setCreatedAt(product.getCreatedAt().format(DATE_FORMATTER));
        }
        if (product.getUpdatedAt() != null) {
            response.setUpdatedAt(product.getUpdatedAt().format(DATE_FORMATTER));
        }

        return response;
    }
}
