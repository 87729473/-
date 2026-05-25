package com.autoreview.mapper;

import com.autoreview.entity.LlmConfigHistory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI模型配置历史记录Mapper
 */
@Mapper
public interface LlmConfigHistoryMapper extends BaseMapper<LlmConfigHistory> {
}
