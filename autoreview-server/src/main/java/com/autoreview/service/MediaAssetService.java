package com.autoreview.service;

import com.autoreview.dto.MediaAssetDTO;
import com.autoreview.entity.MediaAsset;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 素材服务接口
 */
public interface MediaAssetService extends IService<MediaAsset> {

    /**
     * 创建素材记录
     */
    MediaAssetDTO.AssetResponse createAsset(MediaAssetDTO.CreateRequest request, Long userId);

    /**
     * 更新素材（标签、元数据）
     */
    MediaAssetDTO.AssetResponse updateAsset(Long id, MediaAssetDTO.UpdateRequest request);

    /**
     * 获取素材详情
     */
    MediaAssetDTO.AssetResponse getAssetDetail(Long id);

    /**
     * 分页查询素材列表
     */
    MediaAssetDTO.PageResponse listAssets(MediaAssetDTO.ListRequest request);

    /**
     * 删除素材
     */
    void deleteAsset(Long id);

    /**
     * 批量删除素材
     */
    void batchDeleteAssets(java.util.List<Long> ids);

    /**
     * 根据产品ID获取素材列表
     */
    java.util.List<MediaAssetDTO.AssetResponse> getAssetsByProductId(Long productId);

    /**
     * 根据项目ID获取素材列表
     */
    java.util.List<MediaAssetDTO.AssetResponse> getAssetsByProjectId(Long projectId);

    /**
     * 获取类型名称
     */
    String getTypeName(String type);
}
