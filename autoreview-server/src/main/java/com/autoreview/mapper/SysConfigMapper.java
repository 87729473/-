package com.autoreview.mapper;

import com.autoreview.entity.SysConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置数据访问层
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {
}
