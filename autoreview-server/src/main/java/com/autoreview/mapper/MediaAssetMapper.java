package com.autoreview.mapper;

import com.autoreview.entity.MediaAsset;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 素材数据访问层
 */
@Mapper
public interface MediaAssetMapper extends BaseMapper<MediaAsset> {
}
