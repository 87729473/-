package com.autoreview.mapper;

import com.autoreview.entity.Product;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 产品数据访问层
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {
}
