package com.autoreview.mapper;

import com.autoreview.entity.Project;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 测评项目数据访问层
 */
@Mapper
public interface ProjectMapper extends BaseMapper<Project> {
}
